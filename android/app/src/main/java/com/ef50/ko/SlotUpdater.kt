package com.ef50.ko

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Log
import androidx.core.content.FileProvider
import org.json.JSONArray
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Foreground-only: never schedules JobScheduler/alarms, wakes the device, or
 * interrupts libretro. Release notes, update check and installer are explicit
 * controller actions; discovery is due only once in 24 hours.
 */
internal class SlotUpdater(private val context: Context, private val notify: (Int, String) -> Unit) {
    companion object {
        const val CURRENT = 0
        const val AVAILABLE = 1
        const val CHECKING = 2
        const val DOWNLOADING = 3
        const val FAILED = 4
        const val READY = 5
        const val ON_NEWER_BETA = 6
        private const val TAG = "SlotUpdater"

        private const val API = "https://api.github.com/repos/waddey/ko/releases?per_page=100"
        private const val RELEASES = "https://github.com/waddey/ko/releases/"
        private const val MAX_APK = 200L * 1024 * 1024
        private val worker = Executors.newSingleThreadExecutor { task ->
            Thread(task, "slot-updater").apply { priority = Thread.MIN_PRIORITY }
        }

        private fun allowedAsset(raw: String): Boolean {
            val u = runCatching { URL(raw) }.getOrNull() ?: return false
            return u.protocol == "https" &&
                u.host.equals("github.com", true) &&
                SlotUpdatePolicy.assetPath(u.path) &&
                !u.path.contains("..") && u.query == null && u.ref == null
        }

        private fun bytes(url: String, limit: Int): ByteArray {
            val allowed = url == API || allowedAsset(url)
            require(allowed) { "Unexpected release URL" }
            val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = 12_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "ko-update")
            }
            return try {
                val status = connection.responseCode
                if (status != 200) {
                    // Retry only transient service/rate-limit failures;
                    // permanent errors must not hammer the GitHub API.
                    if (status == 429 || status in 500..599) {
                        throw IOException("GitHub HTTP $status")
                    }
                    error("GitHub HTTP $status")
                }
                connection.inputStream.use { input ->
                    val out = java.io.ByteArrayOutputStream()
                    val buffer = ByteArray(8192)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        require(out.size() + read <= limit) { "Release metadata too large" }
                        out.write(buffer, 0, read)
                    }
                    out.toByteArray()
                }
            } finally { connection.disconnect() }
        }
    }

    sealed class ChannelSwitchResult {
        data class InPlaceReady(val version: String, val apk: File) : ChannelSwitchResult()
        data class SavedForCleanSwitch(
            val version: String,
            val savedDisplayPath: String,
            val releasePage: String,
        ) : ChannelSwitchResult()
        data class Failed(val message: String, val releasePage: String) : ChannelSwitchResult()
    }

    private data class Release(val version: String, val page: String, val apk: String, val sha: String)
    private data class ChannelCheckResult(val eligible: Release?, val channelLatest: Release?)
    private val prefs = context.getSharedPreferences("slot-updater-v1", Context.MODE_PRIVATE)
    /** The download's progress, 0 to 100, on the main thread. */
    var onProgress: (Int) -> Unit = {}
    private val running = AtomicBoolean(false)
    private val pendingRecheck = AtomicBoolean(false)
    @Volatile private var latest: Release? = null
    @Volatile private var channelLatest: Release? = null
    @Volatile private var verified: Release? = null

    private fun updateFile() = File(context.cacheDir, "slot-updates").resolve("slot-update.apk")

    private fun ready(release: Release?): Boolean =
        release != null && verified == release && updateFile().isFile

    private fun version() = context.packageManager.getPackageInfo(
        context.packageName, 0).versionName.orEmpty()

    fun enabled(): Boolean = prefs.getBoolean("enabled", true)
    fun toggle(): Boolean {
        val value = !enabled()
        prefs.edit().putBoolean("enabled", value).apply()
        return value
    }

    @Volatile var onStatusChange: ((status: Int, available: String) -> Unit)? = null

    private fun publish(status: Int, text: String = "") {
        val clipped = text.take(48)
        Handler(Looper.getMainLooper()).post {
            notify(status, clipped)
            onStatusChange?.invoke(status, clipped)
        }
    }

    private fun network(): Boolean = runCatching {
        val manager = context.getSystemService(ConnectivityManager::class.java)
        val caps = manager.getNetworkCapabilities(manager.activeNetwork)
        caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }.getOrDefault(false)

    fun onForeground() {
        // A permission/installer round trip must not replace DOWNLOADING
        // or READY with stale metadata while the worker is still running.
        if (running.get()) return
        // Cached metadata must be tied to the installed version that fetched it.
        if (prefs.getString("installed", "") == version()) {
            val name = prefs.getString("latest", "").orEmpty()
            val page = prefs.getString("page", "").orEmpty()
            val apk = prefs.getString("apk", "").orEmpty()
            val sha = prefs.getString("sha", "").orEmpty()
            val allowBeta = com.ef50.ko.ui.ConsoleStore.updateChannel(context) ==
                com.ef50.ko.ui.UpdateChannel.BETA
            if (SlotUpdatePolicy.eligible(version(), name,
                    SlotUpdatePolicy.parse(name)?.pre != null, allowBeta) &&
                SlotUpdatePolicy.releasePage(page) && allowedAsset(apk) &&
                sha.matches(Regex("[0-9a-fA-F]{64}"))) {
                latest = Release(name, page, apk, sha)
            }
        }
        refreshVisibleStatus()
        check(false)
    }

    fun clearCacheAndCheck() {
        latest = null
        channelLatest = null
        verified = null
        runCatching { updateFile().delete() }
        prefs.edit()
            .remove("latest")
            .remove("page")
            .remove("apk")
            .remove("sha")
            .remove("success")
            .remove("failure")
            .apply()
        if (running.get()) {
            pendingRecheck.set(true)
        } else {
            check(true)
        }
    }

    fun openChannelLatestPage() {
        val url = channelLatest?.page ?: latest?.page ?: RELEASES
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }
    }

    fun refreshVisibleStatus() {
        if (running.get()) return
        val release = latest
        val allowBeta = com.ef50.ko.ui.ConsoleStore.updateChannel(context) ==
            com.ef50.ko.ui.UpdateChannel.BETA
        val currentIsPre = SlotUpdatePolicy.parse(version())?.pre != null
        val chLatest = channelLatest
        publish(when {
            ready(release) -> READY
            release != null -> AVAILABLE
            !allowBeta && currentIsPre && chLatest != null -> ON_NEWER_BETA
            else -> CURRENT
        }, release?.version ?: if (!allowBeta && currentIsPre && chLatest != null) chLatest.version else version())
    }

    /**
     * A manual button press is never failed just because Android has not yet
     * marked a freshly-connected Wi-Fi as VALIDATED. Do the brief readiness
     * wait/retries on the existing low-priority worker, never on the UI thread.
     */
    private fun findChannelReleasesWithRetry(): ChannelCheckResult {
        for (attempt in 1..3) {
            if (!network()) {
                if (attempt == 3) throw IOException("Android Internet network not yet validated")
                Log.i(TAG, "Network not yet validated, waiting before GitHub check (attempt $attempt)")
                Thread.sleep(attempt * 650L)
                continue
            }
            try {
                return findChannelReleases()
            } catch (error: IOException) {
                if (attempt == 3) throw error
                Log.w(TAG, "Transient GitHub update check failure; retry $attempt/2", error)
                Thread.sleep(attempt * 650L)
            }
        }
        throw IOException("Unable to check GitHub release metadata")
    }

    fun check(manual: Boolean) {
        if (!manual && !enabled()) return
        // Automatic checks wait for a validated network; explicit checks may
        // start during Android's brief network-validation window.
        if (!manual && !network()) return
        val now = System.currentTimeMillis()
        if (!manual && !SlotUpdatePolicy.due(now, prefs.getLong("success", 0L),
                prefs.getLong("failure", 0L))) return
        if (!running.compareAndSet(false, true)) {
            if (manual) pendingRecheck.set(true)
            return
        }
        publish(CHECKING)
        worker.execute {
            try {
                val result = findChannelReleasesWithRetry()
                val found = result.eligible
                val chLatest = result.channelLatest
                channelLatest = chLatest
                prefs.edit().putLong("success", System.currentTimeMillis())
                    .remove("failure").apply()
                latest = found
                val allowBeta = com.ef50.ko.ui.ConsoleStore.updateChannel(context) ==
                    com.ef50.ko.ui.UpdateChannel.BETA
                val currentIsPre = SlotUpdatePolicy.parse(version())?.pre != null
                if (found != null) {
                    prefs.edit().putString("installed", version())
                        .putString("latest", found.version).putString("page", found.page)
                        .putString("apk", found.apk).putString("sha", found.sha).apply()
                    publish(if (ready(found)) READY else AVAILABLE, found.version)
                } else {
                    prefs.edit().remove("latest").remove("page").remove("apk")
                        .remove("sha").apply()
                    if (!allowBeta && currentIsPre && chLatest != null) {
                        publish(ON_NEWER_BETA, chLatest.version)
                    } else {
                        publish(CURRENT, version())
                    }
                }
            } catch (error: Exception) {
                Log.w(TAG, "Update check failed after readiness/retry checks", error)
                prefs.edit().putLong("failure", System.currentTimeMillis()).apply()
                val cached = latest
                publish(when {
                    ready(cached) -> READY
                    cached != null -> AVAILABLE
                    else -> FAILED
                }, cached?.version.orEmpty())
            } finally {
                running.set(false)
                if (pendingRecheck.compareAndSet(true, false)) {
                    Handler(Looper.getMainLooper()).post { check(true) }
                }
            }
        }
    }

    private fun findRelease(): Release? = findChannelReleases().eligible

    private fun findChannelReleases(): ChannelCheckResult {
        val all = JSONArray(String(bytes(API, 2 * 1024 * 1024)))
        val allowBeta = com.ef50.ko.ui.ConsoleStore.updateChannel(context) ==
            com.ef50.ko.ui.UpdateChannel.BETA
        var bestEligible: Release? = null
        var bestOnChannel: Release? = null
        for (i in 0 until all.length()) {
            val release = all.optJSONObject(i) ?: continue
            if (release.optBoolean("draft")) continue
            val tag = release.optString("tag_name")
            val next = SlotUpdatePolicy.tagVersion(tag) ?: continue
            val isPre = release.optBoolean("prerelease") || SlotUpdatePolicy.parse(next)?.pre != null
            if (isPre && !allowBeta) continue
            val page = release.optString("html_url")
            if (!SlotUpdatePolicy.releasePage(page)) continue
            val assets = release.optJSONArray("assets") ?: continue
            var apk = ""
            var checksumUrl = ""
            var digest = ""
            var rank = 0
            for (j in 0 until assets.length()) {
                val asset = assets.optJSONObject(j) ?: continue
                val name = asset.optString("name")
                val uri = asset.optString("browser_download_url")
                if (!allowedAsset(uri)) continue
                if (name == "SHA256SUMS.txt") checksumUrl = uri
                val r = SlotUpdatePolicy.apkRank(name, next)
                if (r > rank) {
                    rank = r
                    apk = uri
                    digest = asset.optString("digest").removePrefix("sha256:").lowercase()
                }
            }
            if (apk.isBlank()) continue
            var sha = digest.takeIf { it.matches(Regex("[a-f0-9]{64}")) }
            if (sha == null && checksumUrl.isNotBlank()) {
                val expectedName = apk.substringAfterLast('/')
                val sumText = String(bytes(checksumUrl, 32 * 1024))
                sha = sumText.lineSequence().mapNotNull {
                    val parts = Regex("""^([0-9a-fA-F]{64})\s+\*?(\S+)$""")
                        .matchEntire(it.trim()) ?: return@mapNotNull null
                    parts.groupValues[1].lowercase()
                        .takeIf { _ -> parts.groupValues[2] == expectedName }
                }.firstOrNull()
            }
            if (sha == null) continue
            val candidate = Release(next, page, apk, sha)
            if (bestOnChannel == null || SlotUpdatePolicy.newer(next, bestOnChannel.version)) {
                bestOnChannel = candidate
            }
            if (SlotUpdatePolicy.eligible(version(), next, isPre, allowBeta)) {
                if (bestEligible == null || SlotUpdatePolicy.newer(next, bestEligible.version)) {
                    bestEligible = candidate
                }
            }
        }
        return ChannelCheckResult(bestEligible, bestOnChannel)
    }

    fun openNotes() {
        val url = latest?.page ?: RELEASES
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }
    }

    /** Called ONLY after pressing A on Install in Slot's native UI.
     * A previous download can be reused offline, but only after its complete
     * digest, installed-package identity, signer and version are rechecked
     * on the existing worker. A partial file is never handed to Android. */
    fun downloadAndInstall(onVerified: (File) -> Unit) {
        val cached = latest ?: return
        if (!running.compareAndSet(false, true)) return
        val isReady = ready(cached)
        publish(if (isReady) READY else DOWNLOADING, cached.version)
        if (!isReady) Handler(Looper.getMainLooper()).post { onProgress(0) }
        worker.execute {
            val destination = updateFile()
            // PackageManager archive parsing expects an .apk suffix on some Android versions.
            val partial = File(destination.parentFile, "slot-update-staging.apk")
            var release = cached
            var installedReady = false
            try {
                require(allowedAsset(cached.apk))
                require(destination.parentFile?.let { it.isDirectory || it.mkdirs() } == true)
                partial.delete()

                // The exact release previously fetched and verified may be
                // installed again after a deferred or cancelled installer.
                val reusable = SlotUpdatePolicy.matchesApk(destination, cached.sha, MAX_APK) &&
                    validPackage(destination)
                if (reusable) {
                    Log.i(TAG, "Reusing verified APK for ${cached.version}")
                } else {
                    verified = null
                    // Preserve the existing fresh-release check for downloads.
                    release = freshest(cached)
                    if (release !== cached) publish(DOWNLOADING, release.version)
                    require(allowedAsset(release.apk))
                    val conn = (URL(release.apk).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 10_000
                        readTimeout = 20_000
                        instanceFollowRedirects = true
                        setRequestProperty("User-Agent", "ko-update")
                    }
                    try {
                        require(conn.responseCode == 200)
                        require(conn.contentLengthLong < 0 || conn.contentLengthLong <= MAX_APK)
                        val digest = MessageDigest.getInstance("SHA-256")
                        val total = conn.contentLengthLong
                        var shown = -1
                        var lastIndeterminateAt = 0L
                        var count = 0L
                        conn.inputStream.use { input ->
                            FileOutputStream(partial).use { output ->
                                val buf = ByteArray(32 * 1024)
                                while (true) {
                                    val n = input.read(buf)
                                    if (n < 0) break
                                    count += n
                                    require(count <= MAX_APK)
                                    digest.update(buf, 0, n)
                                    output.write(buf, 0, n)
                                    if (total > 0) {
                                        val percent = (count * 100 / total).toInt().coerceIn(0, 100)
                                        if (percent != shown) {
                                            shown = percent
                                            Handler(Looper.getMainLooper()).post { onProgress(percent) }
                                        }
                                    } else {
                                        val nowMs = System.currentTimeMillis()
                                        if (nowMs - lastIndeterminateAt >= 250L) {
                                            lastIndeterminateAt = nowMs
                                            Handler(Looper.getMainLooper()).post { onProgress(-1) }
                                        }
                                    }
                                }
                                output.fd.sync()
                            }
                        }
                        val computed = digest.digest().joinToString("") {
                            "%02x".format(it.toInt() and 255)
                        }
                        require(count > 1024 && computed.equals(release.sha, true)) { "SHA-256 mismatch" }
                        require(validPackage(partial)) { "APK package/signature/version mismatch" }
                    } finally { conn.disconnect() }
                    // FileProvider exposes only the final path. Rename on
                    // the same filesystem after all validation has succeeded.
                    android.system.Os.rename(partial.absolutePath, destination.absolutePath)
                }
                verified = release
                installedReady = true
            } catch (error: Exception) {
                verified = null
                Log.w(TAG, "Update download or verification failed", error)
            } finally {
                partial.delete()
                running.set(false)
            }
            if (installedReady) {
                publish(READY, release.version)
                Handler(Looper.getMainLooper()).post { onVerified(destination) }
            } else publish(FAILED, release.version)
        }
    }

    private fun freshest(cached: Release): Release = try {
        val found = findRelease()
        if (found != null && SlotUpdatePolicy.newer(found.version, cached.version)) {
            Log.i(TAG, "Newer release since the last check: ${found.version} (was ${cached.version})")
            latest = found
            prefs.edit().putString("installed", version())
                .putString("latest", found.version).putString("page", found.page)
                .putString("apk", found.apk).putString("sha", found.sha)
                .putLong("success", System.currentTimeMillis()).apply()
            found
        } else cached
    } catch (error: Exception) {
        Log.w(TAG, "Release re-check before download failed; using ${cached.version}", error)
        cached
    }

    /**
     * Downloads and verifies the latest release on the selected channel even when
     * switching from a higher Beta version to a Stable release. Installs in-place
     * whenever the candidate versionCode is higher than installed; otherwise saves
     * the verified APK into public Downloads so the user can do a clean switch.
     */
    fun downloadChannelSwitch(onResult: (ChannelSwitchResult) -> Unit) {
        val target = channelLatest ?: latest
        if (target == null) {
            Handler(Looper.getMainLooper()).post {
                onResult(ChannelSwitchResult.Failed("No Stable release found yet. Check for Updates first.", RELEASES))
            }
            return
        }
        if (!running.compareAndSet(false, true)) return
        publish(DOWNLOADING, target.version)
        Handler(Looper.getMainLooper()).post { onProgress(0) }
        worker.execute {
            val destination = updateFile()
            val partial = File(destination.parentFile, "slot-update-staging.apk")
            var result: ChannelSwitchResult
            try {
                require(allowedAsset(target.apk))
                require(destination.parentFile?.let { it.isDirectory || it.mkdirs() } == true)
                partial.delete()
                val conn = (URL(target.apk).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 10_000
                    readTimeout = 20_000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "ko-update")
                }
                try {
                    require(conn.responseCode == 200)
                    require(conn.contentLengthLong < 0 || conn.contentLengthLong <= MAX_APK)
                    val digest = MessageDigest.getInstance("SHA-256")
                    val total = conn.contentLengthLong
                    var shown = -1
                    var lastIndeterminateAt = 0L
                    var count = 0L
                    conn.inputStream.use { input ->
                        FileOutputStream(partial).use { output ->
                            val buf = ByteArray(32 * 1024)
                            while (true) {
                                val n = input.read(buf)
                                if (n < 0) break
                                count += n
                                require(count <= MAX_APK)
                                digest.update(buf, 0, n)
                                output.write(buf, 0, n)
                                if (total > 0) {
                                    val percent = (count * 100 / total).toInt().coerceIn(0, 100)
                                    if (percent != shown) {
                                        shown = percent
                                        Handler(Looper.getMainLooper()).post { onProgress(percent) }
                                    }
                                } else {
                                    val nowMs = System.currentTimeMillis()
                                    if (nowMs - lastIndeterminateAt >= 250L) {
                                        lastIndeterminateAt = nowMs
                                        Handler(Looper.getMainLooper()).post { onProgress(-1) }
                                    }
                                }
                            }
                            output.fd.sync()
                        }
                    }
                    val computed = digest.digest().joinToString("") {
                        "%02x".format(it.toInt() and 255)
                    }
                    require(count > 1024 && computed.equals(target.sha, true)) { "SHA-256 mismatch" }
                } finally { conn.disconnect() }

                val (sigOk, candidateCode) = inspectPackage(partial)
                require(sigOk) { "APK package or signature mismatch" }
                val installedCode = context.packageManager
                    .getPackageInfo(context.packageName, 0).longVersionCode
                result = if (SlotUpdatePolicy.canInstallInPlace(installedCode, candidateCode)) {
                    android.system.Os.rename(partial.absolutePath, destination.absolutePath)
                    latest = target
                    verified = target
                    publish(READY, target.version)
                    ChannelSwitchResult.InPlaceReady(target.version, destination)
                } else {
                    val fileName = "ko-${target.version}-arm64.apk"
                    saveVerifiedApkToDownloads(partial, fileName)
                    partial.delete()
                    publish(ON_NEWER_BETA, target.version)
                    ChannelSwitchResult.SavedForCleanSwitch(
                        version = target.version,
                        savedDisplayPath = "Downloads/$fileName",
                        releasePage = target.page,
                    )
                }
            } catch (error: Exception) {
                Log.w(TAG, "Channel switch download failed", error)
                partial.delete()
                publish(if (channelLatest != null) ON_NEWER_BETA else FAILED, target.version)
                result = ChannelSwitchResult.Failed(
                    message = error.message ?: "Download failed",
                    releasePage = target.page,
                )
            } finally {
                partial.delete()
                running.set(false)
            }
            Handler(Looper.getMainLooper()).post { onResult(result) }
        }
    }

    private fun saveVerifiedApkToDownloads(src: File, fileName: String) {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, fileName)
            put(MediaStore.Downloads.MIME_TYPE, "application/vnd.android.package-archive")
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: error("Could not create file in Downloads")
        try {
            resolver.openOutputStream(uri)?.use { out ->
                src.inputStream().use { input -> input.copyTo(out) }
            } ?: error("Could not write to Downloads")
            resolver.update(uri, ContentValues().apply {
                put(MediaStore.Downloads.IS_PENDING, 0)
            }, null, null)
        } catch (e: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            throw e
        }
    }

    private fun inspectPackage(file: File): Pair<Boolean, Long> {
        val pm = context.packageManager
        val flags = PackageManager.GET_SIGNING_CERTIFICATES
        val downloaded = pm.getPackageArchiveInfo(file.absolutePath, flags) ?: return false to -1L
        val installed = pm.getPackageInfo(context.packageName, flags)
        if (downloaded.packageName != context.packageName) return false to downloaded.longVersionCode
        val newSigners = downloaded.signingInfo?.apkContentsSigners ?: return false to downloaded.longVersionCode
        val oldSigners = installed.signingInfo?.apkContentsSigners ?: return false to downloaded.longVersionCode
        val sigOk = oldSigners.isNotEmpty() &&
            oldSigners.map { it.toByteArray().toList() }.toSet() ==
            newSigners.map { it.toByteArray().toList() }.toSet()
        return sigOk to downloaded.longVersionCode
    }

    private fun validPackage(file: File): Boolean {
        val (sigOk, downloadedCode) = inspectPackage(file)
        if (!sigOk) return false
        val installedCode = context.packageManager
            .getPackageInfo(context.packageName, 0).longVersionCode
        return SlotUpdatePolicy.canInstallInPlace(installedCode, downloadedCode)
    }

    fun startInstaller(file: File) {
        require(file == updateFile() && file.isFile) { "Verified APK is no longer available" }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", file)
        context.startActivity(Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            // The installer must not live in slot.'s own task: replacing the
            // package kills that task, leaving "App installed" with an OPEN
            // that does nothing, or a dead dialog when slot. is the home app.
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }
}
