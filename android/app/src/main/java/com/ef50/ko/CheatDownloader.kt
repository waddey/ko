package com.ef50.ko

import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

/**
 * Downloads missing cheats on demand from verified upstream repositories:
 *  - Arcade & Neo Geo (FBNeo): finalburnneo/FBNeo-cheats (.ini) at pinned commit
 *  - Consoles & Handhelds: libretro/libretro-database (.cht) saved into CustomCheats/
 */
internal object CheatDownloader {
    private const val FBNEO_COMMIT = "c72c882746580b38d8e93da27bbc41999024c08f"
    private const val FBNEO_RAW_BASE =
        "https://raw.githubusercontent.com/finalburnneo/FBNeo-cheats/$FBNEO_COMMIT/cheats"
    private const val LIBRETRO_API_BASE =
        "https://api.github.com/repos/libretro/libretro-database/git/trees/master:cht"
    private const val LIBRETRO_RAW_BASE =
        "https://raw.githubusercontent.com/libretro/libretro-database/master/cht"
    private const val USER_AGENT = "ko-android"
    private const val CONNECT_TIMEOUT_MS = 8_000
    private const val READ_TIMEOUT_MS = 10_000
    private const val MAX_FILE_BYTES = 512 * 1024
    private const val INDEX_TTL_MS = 24L * 60L * 60L * 1000L

    private val DEVICES = listOf(
        "Action Replay",
        "Pro Action Replay",
        "Game Genie",
        "GameShark",
        "Code Breaker",
        "Xploder",
        "Game Genie 2",
        "diff",
    )

    private val CHEAT_CODE_REGEX = Regex("""cheat\d+_code\s*=\s*"([^"]+)"""")

    private val LIBRETRO_DIRS: Map<String, List<String>> = mapOf(
        "ATARI2600" to listOf("Atari - 2600"),
        "SEGA32X" to listOf("Sega - 32X"),
        "GB" to listOf("Nintendo - Game Boy"),
        "GBC" to listOf("Nintendo - Game Boy Color"),
        "GBA" to listOf("Nintendo - Game Boy Advance"),
        "NES" to listOf("Nintendo - Nintendo Entertainment System"),
        "SNES" to listOf("Nintendo - Super Nintendo Entertainment System"),
        "MD" to listOf("Sega - Mega Drive - Genesis"),
        "SMS" to listOf("Sega - Master System - Mark III"),
        "GG" to listOf("Sega - Game Gear"),
        "WS" to listOf("Bandai - WonderSwan Color", "Bandai - WonderSwan"),
        "PCE" to listOf("NEC - PC Engine - TurboGrafx 16"),
    )

    data class DownloadSummary(
        val checked: Int,
        val downloaded: Int,
        val alreadyHad: Int,
        val notFound: Int,
        val errors: Int,
    )

    fun fileSafe(name: String): String =
        name.map { c -> if (c in "&*/:`<>?\\|\"") '_' else c }.joinToString("")

    fun stripDevices(stem: String): String {
        var cur = stem
        while (true) {
            var stripped = false
            for (tag in DEVICES) {
                val suffix = " ($tag)"
                if (cur.endsWith(suffix)) {
                    cur = cur.removeSuffix(suffix)
                    stripped = true
                    break
                }
            }
            if (!stripped) return cur
        }
    }

    fun normalizeTitle(name: String): String {
        val bare = StringBuilder()
        var depth = 0
        for (c in name) {
            when (c) {
                '(', '[' -> depth++
                ')', ']' -> if (depth > 0) depth--
                else -> if (depth == 0) bare.append(c)
            }
        }
        return bare.toString()
            .lowercase(Locale.ROOT)
            .split(Regex("[^a-z0-9]+"))
            .filter { it.isNotEmpty() }
            .joinToString(" ")
    }

    fun isValidFbNeoIni(text: String): Boolean {
        val trimmed = text.trimStart()
        if (trimmed.isEmpty() || trimmed.startsWith("<")) return false
        return trimmed.contains("cheat \"")
    }

    fun hasUsableRetroArchCheats(text: String): Boolean {
        val trimmed = text.trimStart()
        if (trimmed.isEmpty() || trimmed.startsWith("<")) return false
        return CHEAT_CODE_REGEX.findAll(trimmed).any { match ->
            match.groupValues[1].trim().isNotEmpty()
        }
    }

    fun matchLibretroFile(romStem: String, remoteFiles: List<String>): String? {
        val candidates = remoteFiles.filter { name ->
            name.endsWith(".cht", ignoreCase = true) && !name.contains("(Rumbles)", ignoreCase = true)
        }
        if (candidates.isEmpty()) return null

        val safeStem = fileSafe(romStem.trim())
        val exact = candidates.filter { stripDevices(it.removeSuffix(".cht")) == safeStem }
        if (exact.isNotEmpty()) {
            return exact.minByOrNull { scoreCandidate(it) }
        }

        val bare = normalizeTitle(romStem)
        if (bare.isEmpty()) return null
        val byTitle = candidates.filter { normalizeTitle(it.removeSuffix(".cht")) == bare }
        if (byTitle.isEmpty()) return null
        return byTitle.minByOrNull { scoreCandidate(it) }
    }

    private fun scoreCandidate(fileName: String): Int {
        val isDiff = if (fileName.contains("(diff)", ignoreCase = true)) 100 else 0
        val regionScore = when {
            fileName.contains("(USA", ignoreCase = true) -> 0
            fileName.contains("(World", ignoreCase = true) -> 1
            fileName.contains("(Europe", ignoreCase = true) -> 2
            fileName.contains("(Japan", ignoreCase = true) -> 3
            else -> 4
        }
        return isDiff + regionScore
    }

    fun downloadMissing(
        filesDir: File,
        cacheDir: File,
        missingJson: String,
        isCancelled: () -> Boolean = { false },
        onProgress: (checked: Int, total: Int, downloaded: Int) -> Unit = { _, _, _ -> },
    ): DownloadSummary {
        val arr = runCatching { JSONArray(missingJson) }.getOrElse { return DownloadSummary(0, 0, 0, 0, 1) }
        val total = arr.length()
        if (total == 0) return DownloadSummary(0, 0, 0, 0, 0)

        var checked = 0
        var downloaded = 0
        var alreadyHad = 0
        var notFound = 0
        var errors = 0
        val indexCache = HashMap<String, List<String>>()

        for (i in 0 until total) {
            if (isCancelled()) break
            val obj = arr.optJSONObject(i) ?: continue
            val platform = obj.optString("p").trim().uppercase(Locale.ROOT)
            val stem = obj.optString("stem").trim()
            val setName = obj.optString("set").trim().lowercase(Locale.ROOT)
            checked++

            if (platform == "ARCADE" || platform == "NEOGEO") {
                val targetSet = setName.ifEmpty { stem.lowercase(Locale.ROOT) }
                when (fetchFbNeoIni(filesDir, targetSet)) {
                    FetchResult.DOWNLOADED -> downloaded++
                    FetchResult.ALREADY_HAD -> alreadyHad++
                    FetchResult.NOT_FOUND -> notFound++
                    FetchResult.ERROR -> errors++
                }
            } else {
                val dirs = LIBRETRO_DIRS[platform]
                if (dirs.isNullOrEmpty()) {
                    notFound++
                } else {
                    when (fetchLibretroCht(filesDir, cacheDir, platform, dirs, stem, indexCache)) {
                        FetchResult.DOWNLOADED -> downloaded++
                        FetchResult.ALREADY_HAD -> alreadyHad++
                        FetchResult.NOT_FOUND -> notFound++
                        FetchResult.ERROR -> errors++
                    }
                }
            }
            if (checked == 1 || checked == total || checked % 3 == 0) {
                onProgress(checked, total, downloaded)
            }
        }
        return DownloadSummary(checked, downloaded, alreadyHad, notFound, errors)
    }

    fun downloadSingleGame(
        filesDir: File,
        cacheDir: File,
        platformDir: String,
        romStem: String,
        setName: String = "",
    ): Boolean {
        val plat = platformDir.trim().uppercase(Locale.ROOT)
        if (plat == "ARCADE" || plat == "NEOGEO") {
            val targetSet = setName.trim().ifEmpty { romStem.trim() }.lowercase(Locale.ROOT)
            return fetchFbNeoIni(filesDir, targetSet) == FetchResult.DOWNLOADED
        }
        val dirs = LIBRETRO_DIRS[plat] ?: return false
        return fetchLibretroCht(filesDir, cacheDir, plat, dirs, romStem.trim(), HashMap()) == FetchResult.DOWNLOADED
    }

    private enum class FetchResult { DOWNLOADED, ALREADY_HAD, NOT_FOUND, ERROR }

    private fun fetchFbNeoIni(filesDir: File, setLower: String): FetchResult {
        if (setLower.isEmpty() || setLower.any { !it.isLetterOrDigit() && it != '_' && it != '-' }) {
            return FetchResult.NOT_FOUND
        }
        val dir = File(filesDir, "BIOS/fbneo/cheats")
        val target = File(dir, "$setLower.ini")
        if (target.isFile && target.length() > 0L) return FetchResult.ALREADY_HAD

        val url = "$FBNEO_RAW_BASE/${encodeSeg(setLower)}.ini"
        val body = httpGetText(url) ?: return FetchResult.ERROR
        if (body.isEmpty()) return FetchResult.NOT_FOUND
        if (!isValidFbNeoIni(body)) return FetchResult.NOT_FOUND

        return runCatching {
            dir.mkdirs()
            writeAtomic(target, body)
            val prefix = ".$setLower.none-"
            dir.listFiles()?.forEach { f ->
                if (f.name.startsWith(prefix)) f.delete()
            }
            FetchResult.DOWNLOADED
        }.getOrElse { FetchResult.ERROR }
    }

    private fun fetchLibretroCht(
        filesDir: File,
        cacheDir: File,
        platformDir: String,
        remoteDirs: List<String>,
        romStem: String,
        memCache: MutableMap<String, List<String>>,
    ): FetchResult {
        if (romStem.isEmpty()) return FetchResult.NOT_FOUND
        val outDir = File(filesDir, "CustomCheats/$platformDir")
        val safeName = fileSafe(romStem)
        val outFile = File(outDir, "$safeName.cht")
        if (outFile.isFile && outFile.length() > 0L) return FetchResult.ALREADY_HAD

        var sawError = false
        for (remoteDir in remoteDirs) {
            val remoteList = memCache.getOrPut(remoteDir) {
                loadRemoteDirectoryIndex(cacheDir, remoteDir) ?: return@getOrPut emptyList<String>().also {
                    sawError = true
                }
            }
            if (remoteList.isEmpty()) continue
            val matchedFile = matchLibretroFile(romStem, remoteList) ?: continue
            val url = "$LIBRETRO_RAW_BASE/${encodeSeg(remoteDir)}/${encodeSeg(matchedFile)}"
            val body = httpGetText(url)
            if (body == null) {
                sawError = true
                continue
            }
            if (body.isEmpty() || !hasUsableRetroArchCheats(body)) continue
            return runCatching {
                outDir.mkdirs()
                writeAtomic(outFile, body)
                FetchResult.DOWNLOADED
            }.getOrElse { FetchResult.ERROR }
        }
        return if (sawError) FetchResult.ERROR else FetchResult.NOT_FOUND
    }

    private fun loadRemoteDirectoryIndex(cacheDir: File, remoteDir: String): List<String>? {
        val cacheKey = remoteDir.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), "_")
        val cacheFile = File(cacheDir, "cheat_tree_v2_$cacheKey.txt")
        if (cacheFile.isFile) {
            val ageMs = System.currentTimeMillis() - cacheFile.lastModified()
            if (ageMs in 0..INDEX_TTL_MS) {
                val cached = runCatching { cacheFile.readLines().filter { it.isNotBlank() } }.getOrNull()
                if (!cached.isNullOrEmpty()) return cached
            }
        }
        val url = "$LIBRETRO_API_BASE/${encodeSeg(remoteDir)}"
        val json = httpGetText(url, maxBytes = 8 * 1024 * 1024) ?: return null
        if (json.isEmpty()) return emptyList()
        return runCatching {
            val tree = JSONObject(json).optJSONArray("tree") ?: return@runCatching emptyList()
            val names = ArrayList<String>(tree.length())
            for (i in 0 until tree.length()) {
                val item = tree.optJSONObject(i) ?: continue
                if (item.optString("type") == "blob") {
                    val path = item.optString("path")
                    if (path.endsWith(".cht", ignoreCase = true)) {
                        names.add(path)
                    }
                }
            }
            cacheDir.mkdirs()
            writeAtomic(cacheFile, names.joinToString("\n"))
            names
        }.getOrNull()
    }

    private fun encodeSeg(segment: String): String =
        URLEncoder.encode(segment, "UTF-8").replace("+", "%20")

    private fun writeAtomic(target: File, text: String) {
        val tmp = File(target.parentFile, "${target.name}.tmp")
        tmp.writeText(text, Charsets.UTF_8)
        if (!tmp.renameTo(target)) {
            target.writeText(text, Charsets.UTF_8)
            tmp.delete()
        }
    }

    /**
     * Returns file text on HTTP 200, empty string on HTTP 404, or null on transient error / timeout.
     */
    private fun httpGetText(urlStr: String, maxBytes: Int = MAX_FILE_BYTES): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                requestMethod = "GET"
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "application/vnd.github+json,text/plain,*/*")
            }
            val code = conn.responseCode
            if (code == HttpURLConnection.HTTP_NOT_FOUND) return ""
            if (code !in 200..299) return null
            conn.inputStream.use { input ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(8192)
                var total = 0
                while (true) {
                    val n = input.read(buf)
                    if (n <= 0) break
                    total += n
                    if (total > maxBytes) return null
                    out.write(buf, 0, n)
                }
                out.toString(Charsets.UTF_8.name())
            }
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }
}
