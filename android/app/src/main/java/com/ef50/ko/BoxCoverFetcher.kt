package com.ef50.ko

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.AtomicFile
import android.util.Log
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.Future

/**
 * Pure-JVM matcher for Libretro Thumbnails `Named_Boxarts` filenames.
 * Zero Android dependencies so matching rules are directly unit-testable.
 */
internal object BoxCoverMatcher {
    private val INVALID_CHARS = Regex("""[&*/:`<>?\\|"]""")
    private val TAG_PARENS = Regex("""\([^)]*\)""")
    private val TAG_BRACKETS = Regex("""\[[^\]]*]""")
    private val NON_ALNUM = Regex("""[^a-z0-9]+""")
    private val TRAILING_ARTICLE = Regex("""^(.*),\s+(the|a|an)$""", RegexOption.IGNORE_CASE)

    class IndexedRepo(
        val exactMap: Map<String, String>,
        val normMap: Map<String, List<String>>,
    ) {
        companion object {
            fun fromFileNames(names: List<String>): IndexedRepo {
                val exact = HashMap<String, String>(names.size * 2)
                val norm = HashMap<String, MutableList<String>>(names.size)
                for (name in names) {
                    if (!name.endsWith(".png", ignoreCase = true)) continue
                    val stem = name.dropLast(4)
                    exact.putIfAbsent(stem.lowercase(Locale.ROOT), name)
                    val key = normalizeTitle(stem)
                    if (key.isNotEmpty()) {
                        norm.getOrPut(key) { ArrayList(2) }.add(name)
                    }
                }
                return IndexedRepo(exact, norm)
            }
        }
    }

    fun sanitizeLibretroName(stem: String): String =
        INVALID_CHARS.replace(stem, "_").trim()

    fun stripExtension(name: String): String {
        val lower = name.lowercase(Locale.ROOT)
        if (lower.endsWith(".p8.png")) return name.dropLast(7)
        val dot = name.lastIndexOf('.')
        return if (dot > 0) name.substring(0, dot) else name
    }

    fun normalizeTitle(raw: String): String {
        var s = stripExtension(raw).trim()
        s = TAG_PARENS.replace(s, " ")
        s = TAG_BRACKETS.replace(s, " ")
        s = s.replace('_', ' ').trim()
        TRAILING_ARTICLE.matchEntire(s)?.let { m ->
            s = "${m.groupValues[2]} ${m.groupValues[1]}"
        }
        return NON_ALNUM.replace(s.lowercase(Locale.ROOT), "")
    }

    fun extractRegionToken(name: String): String? {
        val lower = name.lowercase(Locale.ROOT)
        return when {
            lower.contains("(usa") || lower.contains("(us)") || lower.contains("(u)") -> "usa"
            lower.contains("(world") || lower.contains("(w)") -> "world"
            lower.contains("(europe") || lower.contains("(eu)") || lower.contains("(e)") -> "europe"
            lower.contains("(japan") || lower.contains("(jp)") || lower.contains("(j)") -> "japan"
            else -> null
        }
    }

    fun regionRank(name: String): Int {
        val lower = name.lowercase(Locale.ROOT)
        return when {
            lower.contains("(usa, europe)") -> 100
            lower.contains("(usa)") -> 95
            lower.contains("(usa,") -> 90
            lower.contains("(world)") -> 85
            lower.contains("(europe)") -> 75
            lower.contains("(europe,") -> 70
            lower.contains("(japan)") -> 55
            lower.contains("(japan,") -> 50
            else -> 20
        }
    }

    fun match(filename: String, title: String, repo: IndexedRepo): String? {
        val stem = stripExtension(filename).trim()
        if (stem.isNotEmpty()) {
            val sanitizedStem = sanitizeLibretroName(stem)
            repo.exactMap[sanitizedStem.lowercase(Locale.ROOT)]?.let { return it }
            repo.exactMap[stem.lowercase(Locale.ROOT)]?.let { return it }
        }
        val cleanTitle = title.trim()
        if (cleanTitle.isNotEmpty()) {
            val sanitizedTitle = sanitizeLibretroName(cleanTitle)
            repo.exactMap[sanitizedTitle.lowercase(Locale.ROOT)]?.let { return it }
            repo.exactMap[cleanTitle.lowercase(Locale.ROOT)]?.let { return it }
        }
        val wantedRegion = extractRegionToken(filename)
        for (raw in listOf(stem, cleanTitle)) {
            val norm = normalizeTitle(raw)
            if (norm.isEmpty()) continue
            val candidates = repo.normMap[norm] ?: continue
            if (candidates.size == 1) return candidates[0]
            return candidates.maxByOrNull { cand ->
                val matchBonus = if (wantedRegion != null && extractRegionToken(cand) == wantedRegion) 200 else 0
                val revPenalty = if (cand.contains("(Rev ", ignoreCase = true) || cand.contains("(Beta", ignoreCase = true)) -5 else 0
                matchBonus + regionRank(cand) + revPenalty
            }
        }
        return null
    }
}

/**
 * Fetches retail box art from Libretro Thumbnails (`Named_Boxarts`) on GitHub
 * into `filesDir/BoxCovers/<gameKey>.png`, leaving `filesDir/Labels/` intact
 * so switching between Box Covers and Cartridge Labels is instant.
 */
internal object BoxCoverFetcher {
    private const val TAG = "KoBoxCovers"
    private const val INDEX_TTL_MS = 14L * 24 * 60 * 60 * 1000
    private const val MISS_TTL_MS = 7L * 24 * 60 * 60 * 1000
    private const val MAX_PER_BATCH = 48
    private const val MAX_JSON = 12 * 1024 * 1024
    private const val MAX_IMAGE = 8 * 1024 * 1024
    private const val MAX_BOX_SIDE = 480
    private const val NEXT_BATCH_MS = 1_000L
    private const val API_COOLDOWN_MS = 10L * 60 * 1000
    private val pngSignature = byteArrayOf(-119, 80, 78, 71, 13, 10, 26, 10)

    private val repoMap: Map<String, List<String>> = mapOf(
        Systems.GBA to listOf("Nintendo_-_Game_Boy_Advance"),
        Systems.GB to listOf("Nintendo_-_Game_Boy", "Nintendo_-_Game_Boy_Color"),
        Systems.GBC to listOf("Nintendo_-_Game_Boy_Color", "Nintendo_-_Game_Boy"),
        Systems.NES to listOf("Nintendo_-_Nintendo_Entertainment_System"),
        Systems.SNES to listOf("Nintendo_-_Super_Nintendo_Entertainment_System"),
        Systems.MD to listOf("Sega_-_Mega_Drive_-_Genesis"),
        Systems.SMS to listOf("Sega_-_Master_System_-_Mark_III"),
        Systems.GG to listOf("Sega_-_Game_Gear"),
        Systems.NGP to listOf("SNK_-_Neo_Geo_Pocket_Color", "SNK_-_Neo_Geo_Pocket"),
        Systems.WS to listOf("Bandai_-_WonderSwan_Color", "Bandai_-_WonderSwan"),
        Systems.LYNX to listOf("Atari_-_Lynx"),
        Systems.POKEMINI to listOf("Nintendo_-_Pokemon_Mini"),
        Systems.PCE to listOf("NEC_-_PC_Engine_-_TurboGrafx_16", "NEC_-_PC_Engine_SuperGrafx"),
        Systems.NEOGEO to listOf("SNK_-_Neo_Geo"),
        Systems.ARCADE to listOf("FBNeo_-_Arcade_Games", "MAME"),
        Systems.ATARI2600 to listOf("Atari_-_2600"),
        Systems.SEGA32X to listOf("Sega_-_32X"),
    )

    private val indexCache = ConcurrentHashMap<String, BoxCoverMatcher.IndexedRepo>()
    private val indexLocks = ConcurrentHashMap<String, Any>()
    private val retry = AutoLabelRetryPolicy()
    private val workers = Executors.newFixedThreadPool(4) { task ->
        Thread({
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND)
            task.run()
        }, "ko-box-covers").apply { isDaemon = true }
    }

    @Volatile private var apiBlockedUntil = 0L
    @Volatile private var savedTotal = 0
    @Volatile private var batchDelayMs = NEXT_BATCH_MS

    fun nextBatchDelayMs(): Long = batchDelayMs

    fun resetForRefresh(context: Context) {
        retry.resetAll()
        apiBlockedUntil = 0L
        runCatching { missFile(context).delete() }
    }

    private fun missFile(context: Context): File =
        File(File(context.filesDir, "BoxCovers"), ".misses.tsv")

    private fun loadMisses(context: Context): HashMap<String, Triple<Long, Long, Long>> {
        val out = HashMap<String, Triple<Long, Long, Long>>()
        val f = missFile(context)
        if (!f.isFile) return out
        val oldest = System.currentTimeMillis() - MISS_TTL_MS
        runCatching {
            f.useLines(Charsets.UTF_8) { lines ->
                for (line in lines) {
                    val parts = line.split('\t')
                    if (parts.size < 4) continue
                    val key = parts[0]
                    val size = parts[1].toLongOrNull() ?: continue
                    val mod = parts[2].toLongOrNull() ?: continue
                    val at = parts[3].toLongOrNull() ?: continue
                    if (at >= oldest) out[key] = Triple(size, mod, at)
                }
            }
        }
        return out
    }

    private fun saveMisses(context: Context, misses: Map<String, Triple<Long, Long, Long>>) {
        runCatching {
            val file = missFile(context)
            file.parentFile?.mkdirs()
            val sb = StringBuilder()
            for ((k, v) in misses) {
                sb.append(k).append('\t').append(v.first).append('\t').append(v.second).append('\t').append(v.third).append('\n')
            }
            val atomic = AtomicFile(file)
            val stream = atomic.startWrite()
            try {
                stream.write(sb.toString().toByteArray(Charsets.UTF_8))
                atomic.finishWrite(stream)
            } catch (e: Exception) {
                atomic.failWrite(stream)
                throw e
            }
        }
    }

    private fun encodePathSegment(segment: String): String {
        val bytes = segment.toByteArray(Charsets.UTF_8)
        val out = StringBuilder(bytes.size + 8)
        for (b in bytes) {
            val v = b.toInt() and 0xFF
            val ok = v in 'A'.code..'Z'.code || v in 'a'.code..'z'.code ||
                v in '0'.code..'9'.code || v == '-'.code || v == '_'.code ||
                v == '.'.code || v == '~'.code
            if (ok) out.append(v.toChar())
            else {
                out.append('%')
                out.append("0123456789ABCDEF"[v ushr 4])
                out.append("0123456789ABCDEF"[v and 0x0F])
            }
        }
        return out.toString()
    }

    private fun httpGet(url: String, limit: Int, accept: String? = null): Pair<Int, ByteArray?> {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 9_000
            readTimeout = 15_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "ko-app")
            if (accept != null) setRequestProperty("Accept", accept)
        }
        return try {
            val code = conn.responseCode
            if (code != 200) return code to null
            val out = ByteArrayOutputStream()
            conn.inputStream.use { inp ->
                val buf = ByteArray(32 * 1024)
                while (true) {
                    val n = inp.read(buf)
                    if (n < 0) break
                    if (out.size() + n > limit) return 413 to null
                    out.write(buf, 0, n)
                }
            }
            200 to out.toByteArray()
        } finally {
            conn.disconnect()
        }
    }

    private fun loadIndex(context: Context, repo: String, shouldContinue: () -> Boolean): BoxCoverMatcher.IndexedRepo? {
        indexCache[repo]?.let { return it }
        val lock = indexLocks.computeIfAbsent(repo) { Any() }
        synchronized(lock) {
            indexCache[repo]?.let { return it }
            val dir = File(context.cacheDir, "box-art-index").apply { mkdirs() }
            val file = File(dir, "$repo.txt")
            val now = System.currentTimeMillis()
            if (file.isFile && file.length() > 16L && now - file.lastModified() < INDEX_TTL_MS) {
                val names = runCatching { file.readLines(Charsets.UTF_8).filter { it.isNotBlank() } }.getOrNull()
                if (!names.isNullOrEmpty()) {
                    return BoxCoverMatcher.IndexedRepo.fromFileNames(names).also { indexCache[repo] = it }
                }
            }
            if (!shouldContinue()) return null
            if (now < apiBlockedUntil) {
                // Fall back to stale index on disk if rate-limited
                if (file.isFile && file.length() > 16L) {
                    val names = runCatching { file.readLines(Charsets.UTF_8).filter { it.isNotBlank() } }.getOrNull()
                    if (!names.isNullOrEmpty()) {
                        return BoxCoverMatcher.IndexedRepo.fromFileNames(names).also { indexCache[repo] = it }
                    }
                }
                return null
            }
            val apiUrl = "https://api.github.com/repos/libretro-thumbnails/$repo/git/trees/master:Named_Boxarts"
            val (code, body) = runCatching {
                httpGet(apiUrl, MAX_JSON, accept = "application/vnd.github+json")
            }.getOrElse {
                Log.w(TAG, "Box index fetch failed for $repo", it)
                0 to null
            }
            if (code == 403 || code == 429) {
                apiBlockedUntil = System.currentTimeMillis() + API_COOLDOWN_MS
                Log.w(TAG, "GitHub API rate-limited ($code) while loading box index for $repo; falling back to direct raw fetches")
            }
            if (code == 200 && body != null) {
                val names = runCatching {
                    val arr = JSONObject(String(body, Charsets.UTF_8)).optJSONArray("tree") ?: return@runCatching emptyList()
                    val list = ArrayList<String>(arr.length())
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val path = obj.optString("path")
                        if (path.endsWith(".png", ignoreCase = true) && !path.contains('/')) {
                            list.add(path)
                        }
                    }
                    list
                }.getOrDefault(emptyList())
                if (names.isNotEmpty()) {
                    runCatching {
                        val atomic = AtomicFile(file)
                        val stream = atomic.startWrite()
                        try {
                            stream.write(names.joinToString("\n").toByteArray(Charsets.UTF_8))
                            atomic.finishWrite(stream)
                        } catch (e: Exception) {
                            atomic.failWrite(stream)
                            throw e
                        }
                    }
                    return BoxCoverMatcher.IndexedRepo.fromFileNames(names).also { indexCache[repo] = it }
                }
            }
            if (file.isFile && file.length() > 16L) {
                val names = runCatching { file.readLines(Charsets.UTF_8).filter { it.isNotBlank() } }.getOrNull()
                if (!names.isNullOrEmpty()) {
                    return BoxCoverMatcher.IndexedRepo.fromFileNames(names).also { indexCache[repo] = it }
                }
            }
            return null
        }
    }

    private fun downloadPng(repo: String, fileName: String): Pair<Int, ByteArray?> {
        val url = "https://raw.githubusercontent.com/libretro-thumbnails/$repo/master/Named_Boxarts/${encodePathSegment(fileName)}"
        val (code, raw) = httpGet(url, MAX_IMAGE)
        if (code != 200 || raw == null) return code to null
        if (raw.size < 8 || !raw.copyOfRange(0, 8).contentEquals(pngSignature)) return 422 to null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(raw, 0, raw.size, bounds)
        if (bounds.outWidth !in 32..4096 || bounds.outHeight !in 32..4096) return 422 to null
        if (maxOf(bounds.outWidth, bounds.outHeight) <= MAX_BOX_SIDE) return 200 to raw
        val decoded = BitmapFactory.decodeByteArray(raw, 0, raw.size) ?: return 422 to null
        var scaled: Bitmap? = null
        return try {
            val k = MAX_BOX_SIDE.toFloat() / maxOf(decoded.width, decoded.height).toFloat()
            val nw = (decoded.width * k).toInt().coerceAtLeast(1)
            val nh = (decoded.height * k).toInt().coerceAtLeast(1)
            scaled = Bitmap.createScaledBitmap(decoded, nw, nh, true)
            val out = ByteArrayOutputStream()
            if (scaled.compress(Bitmap.CompressFormat.PNG, 100, out)) 200 to out.toByteArray()
            else 500 to null
        } finally {
            scaled?.recycle()
            decoded.recycle()
        }
    }

    private fun fetchOne(
        context: Context,
        rom: CartStudioCatalog.Rom,
        shouldContinue: () -> Boolean,
    ): String {
        val repos = repoMap[rom.platform] ?: return "NOT_FOUND"
        var sawNetworkError = false
        for (repo in repos) {
            if (!shouldContinue()) return "INTERRUPTED"
            val idx = loadIndex(context, repo, shouldContinue)
            val fileName = if (idx != null) {
                BoxCoverMatcher.match(rom.filename, rom.title, idx)
            } else {
                // Direct raw fallback when GitHub tree API is unavailable/rate-limited
                val stem = BoxCoverMatcher.stripExtension(rom.filename.ifBlank { rom.title })
                val sanitized = BoxCoverMatcher.sanitizeLibretroName(stem)
                if (sanitized.isNotEmpty()) "$sanitized.png" else null
            }
            if (fileName == null) continue
            val (code, png) = runCatching { downloadPng(repo, fileName) }.getOrElse {
                sawNetworkError = true
                0 to null
            }
            when {
                code == 200 && png != null -> {
                    val target = CartLabelPaths.boxFile(context.filesDir, rom.uri)
                    if (target.exists()) return "EXISTS"
                    target.parentFile?.mkdirs()
                    val atomic = AtomicFile(target)
                    val stream = atomic.startWrite()
                    try {
                        stream.write(png)
                        atomic.finishWrite(stream)
                    } catch (e: Exception) {
                        atomic.failWrite(stream)
                        throw e
                    }
                    return "SAVED"
                }
                code == 404 -> continue
                code == 422 -> return "INVALID_ARTWORK"
                else -> sawNetworkError = true
            }
        }
        return if (sawNetworkError) "NETWORK_ERROR" else "NOT_FOUND"
    }

    private fun loadAllRoms(context: Context): List<CartStudioCatalog.Rom> {
        val file = File(context.filesDir, "rom-library-cache-v1.json")
        if (!file.isFile || file.length() !in 1..RomLibrary.CACHE_MAX_BYTES.toLong()) return emptyList()
        val root = runCatching { JSONObject(file.readText(Charsets.UTF_8)) }.getOrNull() ?: return emptyList()
        val arr = root.optJSONArray("games") ?: return emptyList()
        val out = ArrayList<CartStudioCatalog.Rom>(arr.length())
        for (i in 0 until arr.length().coerceAtMost(RomLibrary.MAX_ROMS)) {
            val row = arr.optJSONObject(i) ?: continue
            val platform = row.optString("platform")
            val uri = row.optString("uri")
            if (platform !in repoMap || !uri.startsWith("content://")) continue
            out.add(
                CartStudioCatalog.Rom(
                    uri = uri,
                    platform = platform,
                    title = row.optString("title"),
                    filename = row.optString("filename"),
                    size = row.optLong("size", -1L),
                    modified = row.optLong("modified", -1L),
                )
            )
        }
        return out
    }

    /** Returns true if more bounded batches remain pending. */
    fun fill(context: Context, shouldContinue: () -> Boolean, onSaved: (String) -> Unit): Boolean {
        if (!shouldContinue()) return false
        batchDelayMs = NEXT_BATCH_MS
        val games = ArtworkPriority.order(
            loadAllRoms(context),
            ArtworkPriority.focus(context),
            { it.uri }, { it.platform }, { it.title },
        )
        if (games.isEmpty()) return false

        val misses = loadMisses(context)
        val nowWall = System.currentTimeMillis()
        retry.expireMisses(nowWall, MISS_TTL_MS)

        val missing = games.filter { rom ->
            if (CartLabelPaths.boxFile(context.filesDir, rom.uri).isFile) return@filter false
            val key = runCatching { GameKeys.name(rom.uri) }.getOrNull().orEmpty().ifEmpty { rom.uri }
            val miss = misses[key]
            if (miss != null && miss.first == rom.size && miss.second == rom.modified &&
                nowWall - miss.third < MISS_TTL_MS
            ) {
                return@filter false
            }
            true
        }
        val pending = missing.filter { retry.pending(it.uri) }
        if (pending.isEmpty()) return false

        var checked = games.size - pending.size
        AutoCartLabelDiagnostics.start(checked, games.size, savedTotal)

        val nowElapsed = android.os.SystemClock.elapsedRealtime()
        val due = pending.filter { retry.ready(it.uri, nowElapsed) }.take(MAX_PER_BATCH)
        if (due.isEmpty()) {
            val remaining = pending.filter { retry.pending(it.uri) }
            if (remaining.isEmpty()) return false
            batchDelayMs = maxOf(NEXT_BATCH_MS, retry.nextDelayMs(remaining.map { it.uri }, nowElapsed))
                .coerceAtMost(180_000L)
            return true
        }

        val futures = ArrayList<Pair<CartStudioCatalog.Rom, Future<String>>>(due.size)
        var missesDirty = false
        try {
            for (rom in due) {
                if (!shouldContinue()) break
                val f = workers.submit<String> {
                    if (!shouldContinue()) "INTERRUPTED"
                    else runCatching { fetchOne(context, rom, shouldContinue) }.getOrElse {
                        Log.w(TAG, "Box cover fetch error for ${rom.title.take(60)}", it)
                        "ERROR"
                    }
                }
                futures.add(rom to f)
            }
            for ((rom, future) in futures) {
                if (!shouldContinue()) {
                    future.cancel(true)
                    continue
                }
                val outcome = runCatching { future.get() }.getOrDefault("ERROR")
                val wasPending = retry.pending(rom.uri)
                when (outcome) {
                    "SAVED" -> {
                        savedTotal++
                        retry.finished(rom.uri)
                        onSaved(rom.uri)
                    }
                    "EXISTS" -> retry.finished(rom.uri)
                    "NOT_FOUND", "INVALID_ARTWORK" -> {
                        retry.missed(rom.uri, System.currentTimeMillis())
                        val key = runCatching { GameKeys.name(rom.uri) }.getOrNull().orEmpty().ifEmpty { rom.uri }
                        misses[key] = Triple(rom.size, rom.modified, System.currentTimeMillis())
                        missesDirty = true
                    }
                    "NETWORK_ERROR", "ERROR" -> {
                        retry.transient(rom.uri, android.os.SystemClock.elapsedRealtime())
                    }
                }
                if (wasPending && !retry.pending(rom.uri)) checked++
                AutoCartLabelDiagnostics.result(checked, savedTotal, outcome)
            }
        } finally {
            futures.forEach { it.second.cancel(true) }
            if (missesDirty) saveMisses(context, misses)
        }

        val remaining = pending.filter { retry.pending(it.uri) }
        if (remaining.isEmpty()) return false
        batchDelayMs = maxOf(
            NEXT_BATCH_MS,
            retry.nextDelayMs(remaining.map { it.uri }, android.os.SystemClock.elapsedRealtime()),
        ).coerceAtMost(180_000L)
        return true
    }
}
