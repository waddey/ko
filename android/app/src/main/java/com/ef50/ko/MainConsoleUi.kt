package com.ef50.ko

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.opengl.GLSurfaceView
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.ef50.ko.input.ConsoleAction
import com.ef50.ko.input.ConsoleKeyEngine
import com.ef50.ko.input.KeyMapperOverlay
import com.ef50.ko.input.KeyTrigger
import com.ef50.ko.ui.AppStrings
import com.ef50.ko.ui.CollectionsStore
import com.ef50.ko.ui.ConsoleShellView
import com.ef50.ko.ui.ConsoleStore
import com.ef50.ko.ui.ConsoleTheme
import com.ef50.ko.ui.ConsoleTheme.dp
import com.ef50.ko.ui.ConsoleTheme.styleLabel
import com.ef50.ko.ui.ConsoleTheme.styleTitle
import com.ef50.ko.ui.InGameMenuOverlay
import com.ef50.ko.ui.PlaytimeStore
import com.ef50.ko.ui.SpaceKeyAction
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.concurrent.Executors

/* Zero-GL Minimal Flat Dark Kotlin console UI lifecycle, lazy GL core launcher, and key routing. */

internal val organizerWorker = Executors.newSingleThreadExecutor { r ->
    Thread(r, "ko-organizer").apply { isDaemon = true }
}

internal fun MainActivity.mountConsoleUi(frame: FrameLayout) {
    AppStrings.sync(this)
    ConsoleTheme.syncTheme(this)
    ConsoleTheme.syncScale(this)
    val shell = ConsoleShellView(
        context = this,
        keyEngine = keyEngine,
        versionName = BuildConfig.VERSION_NAME,
        onLaunchRom = { entry, fresh -> launchGameFromConsoleUi(entry, fresh) },
        onFocusRom = { uri -> warmRomFromConsoleUi(uri) },
        onLaunchApp = { pkg ->
            packageManager.getLaunchIntentForPackage(pkg)?.let {
                runCatching { startActivity(it) }
            } ?: SlotToast.makeText(this, "Cannot launch app.", Toast.LENGTH_SHORT).show()
        },
        onSelectCore = { uri, core ->
            runCatching {
                val cfgDir = File(filesDir, "Config").apply { mkdirs() }
                val file = File(cfgDir, "selected_core.ini")
                val key = GameKeys.key(uri)
                val lines = if (file.isFile) file.readLines(Charsets.UTF_8).toMutableList() else mutableListOf()
                val idx = lines.indexOfFirst { it.substringBefore('=').trim() == key }
                if (idx >= 0) lines[idx] = "$key=$core" else lines.add("$key=$core")
                file.writeText(lines.joinToString("\n", postfix = "\n"), Charsets.UTF_8)
                SlotToast.makeText(this, "Core set to ${core.uppercase(Locale.ROOT)}", Toast.LENGTH_SHORT).show()
            }
        },
        onHideGame = { uri ->
            organizerWorker.execute {
                val cmd = JSONObject().put("action", "hide_game").put("key", GameKeys.name(uri)).put("enabled", true)
                runCatching { nativeOrganizerRequest(cmd.toString()) }
            }
        },
        onConfirmHideGame = { title, onConfirmed ->
            runCatching {
                val dialog = SlotModalDialog(
                    this,
                    "HIDE GAME",
                    "Hide \"$title\" from your shelves? You can restore hidden games anytime in Settings → Advanced.",
                )
                dialog.addButton("Keep Game") { dialog.dismiss() }
                dialog.addButton("Hide Game") {
                    dialog.dismiss()
                    onConfirmed()
                }
                dialog.show()
            }
        },
        onRestoreHiddenGames = {
            organizerWorker.execute {
                var restored = 0
                runCatching {
                    val raw = nativeOrganizerRequest("""{"action":"read"}""") ?: return@runCatching
                    val arr = JSONObject(raw).optJSONObject("data")?.optJSONArray("hidden_games")
                        ?: return@runCatching
                    for (i in 0 until arr.length()) {
                        val key = arr.optString(i).trim()
                        if (key.isNotEmpty()) {
                            val cmd = JSONObject().put("action", "hide_game").put("key", key).put("enabled", false)
                            nativeOrganizerRequest(cmd.toString())
                            restored++
                        }
                    }
                }
                runOnUiThread {
                    if (!isDestroyed) {
                        val msg = if (restored > 0) "Restored $restored hidden game${if (restored == 1) "" else "s"}"
                        else "No hidden games found"
                        SlotToast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                        if (restored > 0) refreshLibrary()
                    }
                }
            }
        },
        onManageHiddenApps = { onChanged -> showHiddenAppsDialog(onChanged) },
        onRemoveDuplicateRoms = { removeDuplicateRomsFromConsoleUi() },
        onThemeChangedExternal = {
            rootFrame?.setBackgroundColor(ConsoleTheme.bg)
        },
        onCoverStyleChanged = {
            consoleShell?.clearArtCache()
            AutoCartLabelDiagnostics.clear()
            startAutoCartLabels()
        },
        onTogglePlatform = { platformKey, hideNow ->
            ConsoleStore.setPlatformHidden(this, platformKey, hideNow)
            organizerWorker.execute {
                val cmd = JSONObject().put("action", "hide_system").put("key", platformKey).put("enabled", hideNow)
                runCatching { nativeOrganizerRequest(cmd.toString()) }
            }
        },
        onPickRomFolder = { openRomFolderPicker() },
        onPickBiosFolder = { openBiosFolderPicker() },
        onRefreshLibrary = { refreshLibrary() },
        onPickSaveFolder = { openSharedFolderPicker(MainActivity.SAVE_REQUEST) },
        onPickStateFolder = { openSharedFolderPicker(MainActivity.STATE_REQUEST) },
        onCheckUpdates = { slotUpdater.check(true) },
        onInstallUpdate = {
            ConsoleStore.flush(this)
            keyEngine.save()
            installUpdate()
        },
        onUpdateChannelChanged = { slotUpdater.clearCacheAndCheck() },
        onOpenChannelRelease = { switchToChannelRelease() },
        onOpenRa = { openRetroAchievementsAccount() },
        onShowCredits = {
            runCatching {
                val dialog = SlotModalDialog(
                    this,
                    "CREDITS & LIBRARIES",
                    "ko. Launcher (GPL-3.0-or-later)\n" +
                        "Website: https://kolauncher.com\n" +
                        "Source: https://github.com/waddey/ko\n" +
                        "Scroll with D-Pad Up / Down\n\n" +
                        "STANDALONE APP\n" +
                        "• waddey · ko. pure-Kotlin frontend, themes, hardware probe & key mapper\n\n" +
                        "UPSTREAM FOUNDATIONS & CREDITS\n" +
                        "• Baggio94 · slot-for-android (Android native libretro runtime, RA, save sync & tooling)\n" +
                        "• Brandon Kowalski · Original slot. playshell\n" +
                        "• Markus (MarkusMaribu) · Original artwork\n\n" +
                        "BUILT-IN LIBRETRO CORES\n" +
                        "• Libretro Team / RetroArch · libretro API\n" +
                        "• mGBA, gpSP, Gambatte, PokeDaisy (GBA / GB / GBC)\n" +
                        "• FCEUmm, Nestopia (NES)\n" +
                        "• Snes9x, bsnes (SNES)\n" +
                        "• Genesis Plus GX, PicoDrive, Gearsystem (MD / SMS / GG)\n" +
                        "• Beetle PCE / PCE Fast, Beetle NGP, RACE (PCE / NGP)\n" +
                        "• Beetle WonderSwan, Handy, Beetle Lynx (WS / Lynx)\n" +
                        "• FinalBurn Neo (Arcade / Neo Geo), Geolith, PokeMini, Fake-08\n" +
                        "• Stella 2014 (Atari 2600), PicoDrive (MD / Sega 32X)\n\n" +
                        "ANDROID & KOTLIN LIBRARIES\n" +
                        "• Kotlin Standard Library & Android Open Source Project (AOSP)\n" +
                        "• AndroidX Core (androidx.core)\n" +
                        "• zstd-jni · Zstandard decoder (Meta / Luben Karavelov)\n" +
                        "• JUnit 4 & org.json (JVM testing)\n\n" +
                        "RUST & NATIVE CRATES\n" +
                        "• jni, libc, libloading, gl\n" +
                        "• serde, serde_json, toml\n" +
                        "• ring, rustls, ureq, webpki-roots\n" +
                        "• flate2, lz4_flex, png\n" +
                        "• resvg, usvg, tiny-skia, fontdue, rustybuzz\n" +
                        "• unicode-normalization, tempfile\n\n" +
                        "FONTS, ICONS & INTEGRATIONS\n" +
                        "• SIL Open Font License (OFL) label fonts & system sans-serif / monospace\n" +
                        "• Custom geometric SVG vector icons & controller glyphs\n" +
                        "• RetroAchievements & rcheevos\n" +
                        "• Libretro Thumbnails · Official box art catalog\n" +
                        "• ScreenScraper & RomM integrations",
                )
                dialog.addButton("Close") { dialog.dismiss() }
                dialog.show()
            }
        },
        onExportBackup = { openBackupExportPicker() },
        onImportBackup = { openBackupImportPicker() },
        onFetchCovers = {
            requestArtworkRefresh()
            SlotToast.makeText(this, "Fetching missing cover art in background…", Toast.LENGTH_SHORT).show()
        },
        onCheckCheats = { downloadMissing, onProgress, onDone ->
            if (!cheatDownloadRunning.compareAndSet(false, true)) {
                SlotToast.makeText(this, "Cheat check already running", Toast.LENGTH_SHORT).show()
                return@ConsoleShellView
            }
            cheatWorker.execute {
                try {
                    if (!downloadMissing) {
                        val res = runCatching { nativeScanLibraryCheats() }.getOrDefault("0/0")
                        val parts = res.split('/')
                        val matched = parts.getOrNull(0)?.toIntOrNull() ?: 0
                        val total = parts.getOrNull(1)?.toIntOrNull() ?: 0
                        val msg = "$matched of $total games have cheats ready"
                        runOnUiThread { if (!isDestroyed) onDone(msg) }
                    } else {
                        runOnUiThread { if (!isDestroyed) onProgress("Checking library cheats...") }
                        val missingJson = runCatching { nativeMissingCheatsJson() }.getOrDefault("[]")
                        val summary = CheatDownloader.downloadMissing(
                            filesDir = filesDir,
                            cacheDir = cacheDir,
                            missingJson = missingJson,
                            isCancelled = { isDestroyed },
                        ) { checked, total, saved ->
                            runOnUiThread {
                                if (!isDestroyed) onProgress("Downloading cheats $checked/$total ($saved saved)")
                            }
                        }
                        val res = runCatching { nativeScanLibraryCheats() }.getOrDefault("0/0")
                        val parts = res.split('/')
                        val matched = parts.getOrNull(0)?.toIntOrNull() ?: 0
                        val total = parts.getOrNull(1)?.toIntOrNull() ?: 0
                        val msg = if (summary.checked == 0) {
                            "All $matched of $total supported games already have cheats"
                        } else {
                            "Downloaded ${summary.downloaded} · $matched of $total ready"
                        }
                        runOnUiThread { if (!isDestroyed) onDone(msg) }
                    }
                } finally {
                    cheatDownloadRunning.set(false)
                }
            }
        },
        onResetPlaytime = {
            runCatching {
                val dialog = SlotModalDialog(
                    this,
                    "RESET PLAYTIME",
                    "Clear all recorded playtime and last-played timestamps? Your saves and games are NOT affected.",
                )
                dialog.addButton("Cancel") { dialog.dismiss() }
                dialog.addButton("Reset") {
                    PlaytimeStore.clear(filesDir)
                    consoleShell?.refreshState()
                    dialog.dismiss()
                    SlotToast.makeText(this, "Playtime stats cleared", Toast.LENGTH_SHORT).show()
                }
                dialog.show()
            }
        },
        onManageCollections = { uri, title, onDone -> showManageCollectionsDialog(uri, title, onDone) },
        onCreateCollection = { onDone -> showCreateCollectionDialog(onDone) },
        onManageAllCollections = { onDone -> showManageAllCollectionsDialog(onDone) },
        onPickCustomCover = { uri -> openCustomCoverPicker(uri) },
        onResetCustomCover = { uri -> resetCustomCover(uri) },
        onSurpriseMe = { pool, onJump ->
            showSurpriseGameDialog(
                pool = pool,
                onLaunch = { entry -> launchGameFromConsoleUi(entry, false) },
                onJump = onJump,
            )
        },
        onOpenPlatformDisplay = { showPlatformDisplayPresetsDialog() },
        onReorderPlatforms = { onChanged -> showReorderPlatformsDialog(onChanged) },
        onEmulationPrefsChanged = { syncNativeUserPrefs() },
        onScreenTimersChanged = { rescheduleIdleScreenTimers() },
        onOrientationChanged = { applyScreenOrientation() },
        onRequestImmersive = { immersive() },
        onSleepTimerChanged = { rescheduleSleepTimer() },
        activeSleepLabel = { currentSleepRemainingLabel() },
        onShowHardwareReport = { showHardwareReportDialog() },
        onReportIssue = { showReportIssueDialog() },
    )
    consoleShell = shell
    AutoCartLabelDiagnostics.onProgress = { snap ->
        if (!isDestroyed && !glGameSessionActive) {
            consoleShell?.setArtworkProgress(snap.checked, snap.total, snap.saved, active = true)
        }
    }
    syncNativeUserPrefs()
    frame.addView(shell, FrameLayout.LayoutParams(-1, -1))
    slotUpdater.onStatusChange = { status, available ->
        if (!isDestroyed) consoleShell?.setUpdateStatus(status, available)
    }
    loadHiddenSystemsIntoConsoleUi(shell)
    shell.loadAndroidAppsAsync()

    // Populate cached ROMs off the UI thread so startup and setup transitions stay instant.
    val saved = getSharedPreferences(MainActivity.PREFS, Context.MODE_PRIVATE).getString(MainActivity.ROM_ROOT, null)
    if (saved != null) {
        uiHandler.postDelayed({
            if (!isDestroyed && consoleShell === shell) {
                shell.markInitialLibraryLoaded()
            }
        }, 4000L)
        scanner.execute {
            runCatching {
                val uri = Uri.parse(saved)
                val cached = cachedLibraryGames(uri) ?: return@runCatching
                val entries = RomLibrary.indexEntries(cached)
                runOnUiThread {
                    if (!isDestroyed && consoleShell === shell) {
                        shell.setGames(entries)
                    }
                }
            }
        }
    }
}

private fun MainActivity.removeDuplicateRomsFromConsoleUi() {
    val shell = consoleShell ?: return
    val roms = shell.currentRoms()
    if (roms.isEmpty()) {
        SlotToast.makeText(this, "No ROMs loaded to scan.", Toast.LENGTH_SHORT).show()
        return
    }
    scanner.execute {
        val favorites = ConsoleStore.loadFavorites(filesDir)
        val recents = ConsoleStore.loadRecents(filesDir)
        val savedUris = collectSavedRomUris(filesDir, roms)
        val regionPrio = ConsoleStore.regionPriority(this)
        val scanMode = ConsoleStore.duplicateScanMode(this)
        val hashFn: ((RomLibrary.IndexEntry) -> String?)? =
            if (scanMode == DuplicateRomFinder.DuplicateScanMode.TITLE_AND_SHA1) {
                { entry -> computeSafSha1(entry.uri) }
            } else null
        val report = DuplicateRomFinder.findDuplicates(
            entries = roms,
            favorites = favorites,
            recents = recents,
            saved = savedUris,
            keyOf = { GameKeys.name(it.uri) },
            regionPriority = regionPrio,
            hashOf = hashFn,
        )
        runOnUiThread {
            if (isDestroyed) return@runOnUiThread
            if (report.totalDuplicates == 0) {
                SlotToast.makeText(this, "No duplicate ROMs found.", Toast.LENGTH_SHORT).show()
                return@runOnUiThread
            }
            val saved = getSharedPreferences(MainActivity.PREFS, Context.MODE_PRIVATE)
                .getString(MainActivity.ROM_ROOT, null)
            val rootUri = saved?.let(Uri::parse)
            val canWrite = rootUri != null && contentResolver.persistedUriPermissions.any {
                it.uri == rootUri && it.isWritePermission
            }
            if (!canWrite) {
                SlotToast.makeText(
                    this,
                    "Found ${report.totalDuplicates} duplicates, but ROM folder is read-only. Re-select it with write access.",
                    Toast.LENGTH_LONG,
                ).show()
                return@runOnUiThread
            }
            val mb = String.format(Locale.US, "%.1f", report.reclaimableBytes / (1024.0 * 1024.0))
            val preview = report.groups.take(6).joinToString("\n") { g ->
                val remNames = g.remove.joinToString(", ") { it.filename.ifBlank { it.title } }
                "• [${g.platform}] Keep: ${g.keep.filename}\n  Remove: $remNames"
            }
            val more = if (report.groups.size > 6) "\n…and ${report.groups.size - 6} more groups." else ""
            val msg = "Found ${report.totalDuplicates} duplicate ROM(s) across ${report.groups.size} game(s) (~$mb MB).\n" +
                "Favorites, recents, and saves are ALWAYS kept.\n\n" +
                preview + more
            val dialog = SlotModalDialog(this, "REMOVE DUPLICATE ROMS", msg)
            dialog.addButton("Cancel") { dialog.dismiss() }
            dialog.addButton("Remove ${report.totalDuplicates} Duplicates") {
                dialog.dismiss()
                deleteDuplicateRomsConfirmed(report)
            }
            dialog.show()
        }
    }
}

private fun MainActivity.deleteDuplicateRomsConfirmed(report: DuplicateRomFinder.DuplicateReport) {
    SlotToast.makeText(this, "Removing ${report.totalDuplicates} duplicate ROMs…", Toast.LENGTH_SHORT).show()
    scanner.execute {
        val removedUris = HashSet<String>()
        var failed = 0
        for (group in report.groups) {
            for (dup in group.remove) {
                val ok = try {
                    android.provider.DocumentsContract.deleteDocument(contentResolver, Uri.parse(dup.uri))
                } catch (e: Exception) {
                    SlotLog.w(MainActivity.TAG, "Failed to delete duplicate ${dup.filename}", e)
                    false
                }
                if (ok) removedUris.add(dup.uri) else failed++
            }
        }
        if (removedUris.isNotEmpty()) {
            val saved = getSharedPreferences(MainActivity.PREFS, Context.MODE_PRIVATE)
                .getString(MainActivity.ROM_ROOT, null)?.let(Uri::parse)
            if (saved != null) {
                runCatching {
                    val games = cachedLibraryGames(saved)?.let { org.json.JSONArray(it) }
                    if (games != null) {
                        val kept = org.json.JSONArray()
                        for (i in 0 until games.length()) {
                            val obj = games.optJSONObject(i) ?: continue
                            if (obj.optString("uri") !in removedUris) kept.put(obj)
                        }
                        storeCachedLibrary(saved, kept.toString())
                    }
                }
            }
        }
        runOnUiThread {
            if (isDestroyed) return@runOnUiThread
            consoleShell?.let { shell ->
                val remaining = shell.currentRoms().filterNot { it.uri in removedUris }
                shell.setGames(remaining)
            }
            val note = if (failed == 0) "Removed ${removedUris.size} duplicate ROM(s)."
            else "Removed ${removedUris.size}, failed $failed."
            SlotToast.makeText(this, note, Toast.LENGTH_LONG).show()
            if (removedUris.isNotEmpty()) refreshLibrary()
        }
    }
}

private fun collectSavedRomUris(filesDir: File, roms: List<RomLibrary.IndexEntry>): Set<String> {
    val savedDigests = HashSet<String>()
    val savedStems = HashSet<String>()
    val savesDir = File(filesDir, "Saves")
    val skipDirs = setOf("FolderBackups", "RetroAchievements", "Resume", "ManualLinks")
    if (savesDir.isDirectory) {
        savesDir.listFiles()?.forEach { child ->
            if (child.isFile && child.length() > 0L) {
                val prefix = child.name.substringBefore('.').lowercase(Locale.ROOT)
                if (prefix.length >= 16) savedDigests.add(prefix)
            } else if (child.isDirectory && child.name !in skipDirs) {
                val isDigestDir = child.name == "ManualImports" || child.name == "ManualExports"
                child.listFiles()?.forEach { f ->
                    if (!f.isFile || f.length() <= 0L) return@forEach
                    if (isDigestDir) {
                        val prefix = f.name.substringBefore('.').lowercase(Locale.ROOT)
                        if (prefix.length >= 16) savedDigests.add(prefix)
                    } else {
                        val stem = saveFileStem(f.name)
                        if (stem.isNotEmpty()) savedStems.add(stem)
                    }
                }
            }
        }
    }
    val statesDir = File(filesDir, "States")
    if (statesDir.isDirectory) {
        statesDir.listFiles()?.forEach { child ->
            if (child.isDirectory) {
                child.listFiles()?.forEach { f ->
                    if (f.isFile && f.length() > 0L) {
                        val stem = saveFileStem(f.name)
                        if (stem.isNotEmpty()) savedStems.add(stem)
                    }
                }
            }
        }
    }
    if (savedDigests.isEmpty() && savedStems.isEmpty()) return emptySet()

    val protected = HashSet<String>()
    for (entry in roms) {
        val hasDigest = savedDigests.isNotEmpty() && runCatching {
            GameKeys.digest(entry.uri).lowercase(Locale.ROOT) in savedDigests ||
                GameKeys.legacyDigest(entry.uri).lowercase(Locale.ROOT) in savedDigests
        }.getOrDefault(false)
        if (hasDigest) {
            protected.add(entry.uri)
            continue
        }
        if (savedStems.isNotEmpty()) {
            val rawName = entry.filename.ifBlank { entry.title }
            val stem = romFileStem(rawName)
            if (stem.isNotEmpty() && stem in savedStems) {
                protected.add(entry.uri)
            }
        }
    }
    return protected
}

private fun saveFileStem(fileName: String): String {
    val lower = fileName.lowercase(Locale.ROOT)
    return when {
        lower.endsWith(".state.auto") -> lower.removeSuffix(".state.auto")
        lower.endsWith(".state.png") -> lower.removeSuffix(".state.png")
        '.' in lower -> lower.substringBeforeLast('.')
        else -> lower
    }
}

private fun romFileStem(fileName: String): String {
    val lower = fileName.lowercase(Locale.ROOT)
    return when {
        lower.endsWith(".p8.png") -> lower.removeSuffix(".p8.png")
        '.' in lower -> lower.substringBeforeLast('.')
        else -> lower
    }
}

private fun MainActivity.loadHiddenSystemsIntoConsoleUi(shell: ConsoleShellView) {
    val persisted = ConsoleStore.hiddenSystems(this)
    if (persisted.isNotEmpty()) {
        shell.setHiddenSystems(persisted)
    }
    organizerWorker.execute {
        val merged = LinkedHashSet<String>(persisted)
        var addedFromLegacy = false
        runCatching {
            val raw = nativeOrganizerRequest("""{"action":"read"}""") ?: return@runCatching
            val root = JSONObject(raw)
            val arr = root.optJSONObject("data")?.optJSONArray("hidden_systems") ?: return@runCatching
            for (i in 0 until arr.length()) {
                val k = arr.optString(i).trim().lowercase(Locale.ROOT)
                if (k.isNotEmpty() && merged.add(k)) {
                    addedFromLegacy = true
                }
            }
        }
        if (addedFromLegacy) {
            ConsoleStore.setHiddenSystems(this, merged)
        }
        runOnUiThread {
            if (!isDestroyed && consoleShell === shell) {
                shell.setHiddenSystems(merged)
            }
        }
    }
}

internal fun MainActivity.ensureGlSurface() {
    val frame = rootFrame ?: return
    val renderer = glRenderer ?: return
    if (hasView) return
    view = SlotPresenter(this, renderer)
    frame.addView(view.surfaceView, 0, FrameLayout.LayoutParams(-1, -1))
}

private var pendingWarmUri: String? = null
private var warmDebounceRun: Runnable? = null
private data class PendingRelaunch(
    val entry: RomLibrary.IndexEntry,
    val fresh: Boolean,
    val loadSlot: Pair<RetroArchStorage.Target, Int>? = null,
)

private var pendingRestartRun: Runnable? = null
private var pendingRelaunch: PendingRelaunch? = null
private var modernSelectHeld: Boolean = false
private var modernStartHeld: Boolean = false
private var kidSettingsHoldRun: Runnable? = null
private var activeGameStartedAtMs: Long = 0L
private var sleepDeadlineMs: Long = 0L
private var sleepWarn5Run: Runnable? = null
private var sleepWarn1Run: Runnable? = null
private var sleepFireRun: Runnable? = null
private var pendingPauseScreenshotPng: ByteArray? = null
private var activePauseBrightness: Float = -1f
private var idleScreenState: Int = 0 // 0 = active, 1 = dimmed, 2 = off blackout veil
private var lastIdleResetAtMs: Long = 0L
private var idleDimRun: Runnable? = null
private var idleOffRun: Runnable? = null
private var idleDimAnim: android.animation.ValueAnimator? = null
private var screenOffVeil: View? = null

internal fun MainActivity.isIdleScreenOff(): Boolean = idleScreenState == 2

internal fun MainActivity.cancelIdleScreenTimers() {
    idleDimRun?.let { uiHandler.removeCallbacks(it) }; idleDimRun = null
    idleOffRun?.let { uiHandler.removeCallbacks(it) }; idleOffRun = null
    idleDimAnim?.cancel(); idleDimAnim = null
}

private fun MainActivity.restoreScreenBrightnessFromIdle() {
    runCatching {
        val lp = window.attributes
        val target = if (glGameSessionActive && activePauseBrightness >= 0f) {
            activePauseBrightness.coerceIn(0.05f, 1.0f)
        } else {
            android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        }
        if (lp.screenBrightness != target) {
            lp.screenBrightness = target
            window.attributes = lp
        }
    }
}

private fun MainActivity.dismissScreenOffVeil() {
    val veil = screenOffVeil ?: return
    screenOffVeil = null
    rootFrame?.removeView(veil)
}

internal fun MainActivity.syncKeepScreenOn(playingUnpaused: Boolean = (resumed && nativeIsPlaying() && nativeGameUnpaused() && !(hasLidCover && lidCover.closed))) {
    if (idleScreenState == 2) {
        keepScreenOn(false)
    } else if (ConsoleStore.screenOffMinutes(this) > 0 && resumed) {
        keepScreenOn(true)
    } else {
        keepScreenOn(playingUnpaused)
    }
}

internal fun MainActivity.clearIdleScreenStateForPause() {
    cancelIdleScreenTimers()
    if (idleScreenState == 1) {
        restoreScreenBrightnessFromIdle()
        idleScreenState = 0
    } else if (idleScreenState == 2) {
        dismissScreenOffVeil()
        restoreScreenBrightnessFromIdle()
        idleScreenState = 0
    }
    keepScreenOn(false)
}

internal fun MainActivity.wakeFromIdleScreen(consumeWake: Boolean): Boolean {
    if (!modernUiActive || duplicate) return false
    val now = android.os.SystemClock.elapsedRealtime()
    return when (idleScreenState) {
        0 -> {
            if (now - lastIdleResetAtMs >= 2_000L) {
                rescheduleIdleScreenTimers()
            }
            false
        }
        1 -> {
            idleScreenState = 0
            restoreScreenBrightnessFromIdle()
            rescheduleIdleScreenTimers()
            false
        }
        else -> {
            idleScreenState = 0
            dismissScreenOffVeil()
            restoreScreenBrightnessFromIdle()
            rescheduleIdleScreenTimers()
            immersive()
            consumeWake
        }
    }
}

internal fun MainActivity.rescheduleIdleScreenTimers() {
    if (!modernUiActive || duplicate || isDestroyed) return
    cancelIdleScreenTimers()
    if (idleScreenState == 2) {
        dismissScreenOffVeil()
        restoreScreenBrightnessFromIdle()
        idleScreenState = 0
    } else if (idleScreenState == 1) {
        restoreScreenBrightnessFromIdle()
        idleScreenState = 0
    }
    lastIdleResetAtMs = android.os.SystemClock.elapsedRealtime()
    val dimSec = ConsoleStore.screenDimSeconds(this)
    val offMin = ConsoleStore.screenOffMinutes(this)
    syncKeepScreenOn()
    if (!resumed) return

    val activelyPlaying = glGameSessionActive && inGameMenu == null && inGameKeyMapper == null
    if (!activelyPlaying && dimSec > 0 && (offMin == 0 || dimSec < offMin * 60)) {
        val dimTask = Runnable {
            if (isDestroyed || !resumed || idleScreenState != 0) return@Runnable
            idleScreenState = 1
            runCatching {
                val from = window.attributes.screenBrightness.let { if (it < 0f) 0.65f else it }
                val target = 0.04f.coerceAtMost(from)
                idleDimAnim?.cancel()
                idleDimAnim = android.animation.ValueAnimator.ofFloat(from, target).apply {
                    duration = 600L
                    addUpdateListener { anim ->
                        if (idleScreenState != 1 || isDestroyed) return@addUpdateListener
                        val lp = window.attributes
                        val v = anim.animatedValue as Float
                        if (lp.screenBrightness != v) {
                            lp.screenBrightness = v
                            window.attributes = lp
                        }
                    }
                    start()
                }
            }
        }
        idleDimRun = dimTask
        uiHandler.postDelayed(dimTask, dimSec * 1_000L)
    }

    if (offMin > 0) {
        val offTask = Runnable {
            if (isDestroyed || !resumed || idleScreenState == 2) return@Runnable
            idleDimAnim?.cancel()
            idleDimAnim = null
            idleScreenState = 2
            if (glGameSessionActive && nativeIsPlaying() && inGameMenu == null) {
                runCatching { showInGameMenu() }
            }
            keepScreenOn(false)
            runCatching {
                val lp = window.attributes
                lp.screenBrightness = 0.0f
                window.attributes = lp
            }
            val frame = rootFrame
            if (frame != null && screenOffVeil == null) {
                val veil = View(this).apply {
                    setBackgroundColor(android.graphics.Color.BLACK)
                    isClickable = true
                    isFocusable = true
                    setOnClickListener { wakeFromIdleScreen(consumeWake = true) }
                }
                screenOffVeil = veil
                frame.addView(veil, FrameLayout.LayoutParams(-1, -1))
            }
        }
        idleOffRun = offTask
        uiHandler.postDelayed(offTask, offMin * 60_000L)
    }
}

internal fun MainActivity.syncNativeUserPrefs() {
    runCatching {
        nativeSetUserPrefs(
            ConsoleStore.showFpsCounter(this),
            ConsoleStore.fastForwardSpeed(this),
        )
    }
}

internal fun MainActivity.computeSafSha1(rawUri: String): String? = runCatching {
    val digest = java.security.MessageDigest.getInstance("SHA-1")
    contentResolver.openInputStream(Uri.parse(rawUri))?.use { inp ->
        val buf = ByteArray(64 * 1024)
        while (true) {
            val n = inp.read(buf)
            if (n < 0) break
            digest.update(buf, 0, n)
        }
    } ?: return null
    digest.digest().joinToString("") { "%02x".format(it.toInt() and 255) }
}.getOrNull()

internal fun MainActivity.openBackupExportPicker() {
    val stamp = java.text.SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(java.util.Date())
    val intent = android.content.Intent(android.content.Intent.ACTION_CREATE_DOCUMENT).apply {
        addCategory(android.content.Intent.CATEGORY_OPENABLE)
        type = "application/zip"
        putExtra(android.content.Intent.EXTRA_TITLE, "ko-backup-$stamp.zip")
    }
    runCatching { startActivityForResult(intent, MainActivity.EXPORT_BACKUP_REQUEST) }
        .onFailure { SlotToast.makeText(this, "No file picker available.", Toast.LENGTH_SHORT).show() }
}

internal fun MainActivity.openBackupImportPicker() {
    val intent = android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT).apply {
        addCategory(android.content.Intent.CATEGORY_OPENABLE)
        type = "application/zip"
    }
    runCatching { startActivityForResult(intent, MainActivity.IMPORT_BACKUP_REQUEST) }
        .onFailure { SlotToast.makeText(this, "No file picker available.", Toast.LENGTH_SHORT).show() }
}

internal fun MainActivity.handleBackupExportResult(uri: Uri) {
    SlotToast.makeText(this, "Exporting backup…", Toast.LENGTH_SHORT).show()
    organizerWorker.execute {
        val result = runCatching {
            contentResolver.openOutputStream(uri)?.use { out ->
                BackupZipManager.exportBackupZip(this, out)
            } ?: error("Cannot open output file")
        }
        runOnUiThread {
            if (isDestroyed) return@runOnUiThread
            result.onSuccess { res ->
                val mb = String.format(Locale.US, "%.1f", res.bytes / (1024.0 * 1024.0))
                SlotToast.makeText(this, "Backup saved (${res.files} files, $mb MB)", Toast.LENGTH_LONG).show()
            }.onFailure { err ->
                SlotToast.makeText(this, "Export failed: ${err.message}", Toast.LENGTH_LONG).show()
            }
        }
    }
}

internal fun MainActivity.handleBackupImportResult(uri: Uri) {
    SlotToast.makeText(this, "Restoring backup…", Toast.LENGTH_SHORT).show()
    organizerWorker.execute {
        val result = runCatching {
            contentResolver.openInputStream(uri)?.use { inp ->
                BackupZipManager.importBackupZip(this, inp)
            } ?: error("Cannot open backup file")
        }
        runOnUiThread {
            if (isDestroyed) return@runOnUiThread
            result.onSuccess { res ->
                keyEngine.reload()
                ConsoleTheme.syncTheme(this)
                ConsoleTheme.syncScale(this)
                consoleShell?.setHiddenSystems(ConsoleStore.hiddenSystems(this))
                consoleShell?.applyTheme()
                consoleShell?.applyDisplayScale()
                consoleShell?.refreshState()
                syncNativeUserPrefs()
                SlotToast.makeText(this, "Restored ${res.files} files cleanly", Toast.LENGTH_LONG).show()
            }.onFailure { err ->
                SlotToast.makeText(this, "Restore failed: ${err.message}", Toast.LENGTH_LONG).show()
            }
        }
    }
}

internal fun MainActivity.showHardwareReportDialog() {
    runCatching {
        val report = HardwareCapabilities.detect(this)
        val dialog = SlotModalDialog(this, "HARDWARE REPORT", report.formatFullReport())
        dialog.addButton("Close") { dialog.dismiss() }
        dialog.show()
    }
}

internal fun MainActivity.showReportIssueDialog() {
    runCatching {
        var kind = IssueReportHelper.IssueKind.BUG
        val hw = HardwareCapabilities.detect(this)
        val (ramMb, tier) = ConsoleStore.ramSummary()
        val diag = IssueReportHelper.Diagnostics(
            appVersion = BuildConfig.VERSION_NAME,
            androidVersion = "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            deviceModel = listOf(Build.MANUFACTURER, Build.MODEL).filter { !it.isNullOrBlank() }.joinToString(" "),
            socName = hw.spec.socName,
            gpuSummary = listOf(hw.spec.gpuVendor, hw.spec.gpuRenderer).filter { it.isNotBlank() }.joinToString(" "),
            glesLabel = hw.glesLabel,
            ramTier = "${ConsoleStore.tierLabel(tier)} ($ramMb MiB)",
            themeName = ConsoleStore.themeMode(this).label,
            coverStyle = ConsoleStore.coverArtStyle(this).label,
            controllerProfile = ConsoleStore.effectiveProfile(this).label,
        )
        fun copyReport(title: String, details: String, note: String) {
            val body = IssueReportHelper.formatBody(kind, details, diag)
            val clipText = buildString {
                if (title.isNotBlank()) appendLine("Title: $title")
                appendLine("Label: ${kind.githubLabel}")
                appendLine("URL: ${IssueReportHelper.ISSUES_NEW_URL}")
                appendLine()
                append(body)
            }
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cm?.setPrimaryClip(ClipData.newPlainText("ko. issue report", clipText))
            SlotToast.makeText(this, note, Toast.LENGTH_LONG).show()
        }

        val dialog = SlotModalDialog(
            this,
            "SUBMIT GITHUB ISSUE",
            "Pre-fills a GitHub issue on waddey/ko with non-personal device diagnostics.",
        )
        dialog.addChoice("TYPE", listOf("Bug Report", "Feature Request"), 0) { idx ->
            kind = if (idx == 0) IssueReportHelper.IssueKind.BUG else IssueReportHelper.IssueKind.FEATURE
        }
        val titleInput = dialog.addInput("TITLE", "Short summary (optional)")
        val detailsInput = dialog.addInput("DETAILS", "What happened or what should be added")
        dialog.addButton("Open on GitHub") {
            val title = titleInput.text?.toString().orEmpty().trim()
            val details = detailsInput.text?.toString().orEmpty().trim()
            val url = IssueReportHelper.buildIssueUrl(kind, title, details, diag)
            val opened = runCatching {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            }.isSuccess
            if (!opened) {
                copyReport(title, details, "No browser found. Report & link copied to clipboard.")
            }
            dialog.dismiss()
        }
        dialog.addButton("Copy Report & Link") {
            val title = titleInput.text?.toString().orEmpty().trim()
            val details = detailsInput.text?.toString().orEmpty().trim()
            copyReport(title, details, "Issue report copied to clipboard.")
        }
        dialog.addButton("Cancel") { dialog.dismiss() }
        dialog.show()
    }
}

internal fun MainActivity.showCreateCollectionDialog(onDone: () -> Unit) {
    runCatching {
        val dialog = SlotModalDialog(this, "NEW COLLECTION", "Type a custom name or pick a starter list:")
        val input = dialog.addInput("Collection Name", "e.g. Kids Picks")
        dialog.addButton("Create Typed") {
            val typed = input.text?.toString().orEmpty().trim()
            if (CollectionsStore.create(filesDir, typed)) {
                SlotToast.makeText(this, "Created \"$typed\"", Toast.LENGTH_SHORT).show()
                onDone()
                dialog.dismiss()
            } else {
                SlotToast.makeText(this, "Enter a unique name", Toast.LENGTH_SHORT).show()
            }
        }
        for (starter in CollectionsStore.STARTER_NAMES) {
            dialog.addButton("+ $starter") {
                if (CollectionsStore.create(filesDir, starter)) {
                    SlotToast.makeText(this, "Created \"$starter\"", Toast.LENGTH_SHORT).show()
                    onDone()
                }
                dialog.dismiss()
            }
        }
        dialog.addButton("Cancel") { dialog.dismiss() }
        dialog.show()
    }
}

internal fun MainActivity.openCustomCoverPicker(romUri: String) {
    pendingCustomCoverUri = romUri
    val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
        addCategory(Intent.CATEGORY_OPENABLE)
        type = "image/*"
    }
    runCatching { startActivityForResult(intent, MainActivity.PICK_CUSTOM_COVER_REQUEST) }
        .onFailure {
            pendingCustomCoverUri = null
            SlotToast.makeText(this, "No image picker available.", Toast.LENGTH_SHORT).show()
        }
}

internal fun MainActivity.handleCustomCoverPicked(romUri: String, imageUri: Uri) {
    SlotToast.makeText(this, "Saving custom cover…", Toast.LENGTH_SHORT).show()
    organizerWorker.execute {
        val ok = runCatching {
            val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(imageUri)?.use { inp ->
                android.graphics.BitmapFactory.decodeStream(inp, null, bounds)
            }
            var sample = 1
            while (bounds.outWidth / sample > 960 || bounds.outHeight / sample > 960) sample *= 2
            val opts = android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }
            val decoded = contentResolver.openInputStream(imageUri)?.use { inp ->
                android.graphics.BitmapFactory.decodeStream(inp, null, opts)
            } ?: return@runCatching false

            val maxDim = 480
            val w = decoded.width.coerceAtLeast(1)
            val h = decoded.height.coerceAtLeast(1)
            val scale = (maxDim.toFloat() / maxOf(w, h)).coerceAtMost(1f)
            val scaled = if (scale < 1f) {
                android.graphics.Bitmap.createScaledBitmap(
                    decoded,
                    (w * scale).toInt().coerceAtLeast(1),
                    (h * scale).toInt().coerceAtLeast(1),
                    true,
                ).also { if (it !== decoded) decoded.recycle() }
            } else decoded

            val dest = if (ConsoleStore.coverArtStyle(this) == com.ef50.ko.ui.CoverArtStyle.CARTRIDGE_LABELS) {
                CartLabelPaths.file(filesDir, romUri)
            } else {
                CartLabelPaths.boxFile(filesDir, romUri)
            }
            dest.parentFile?.mkdirs()
            val tmp = File(dest.parentFile, dest.name + ".tmp")
            tmp.outputStream().buffered().use { out ->
                scaled.compress(android.graphics.Bitmap.CompressFormat.PNG, 92, out)
            }
            scaled.recycle()
            if (!tmp.renameTo(dest)) {
                tmp.copyTo(dest, overwrite = true)
                tmp.delete()
            }
            true
        }.getOrDefault(false)
        runOnUiThread {
            if (isDestroyed) return@runOnUiThread
            if (ok) {
                consoleShell?.onCustomCoverUpdated(romUri)
                SlotToast.makeText(this, "Custom cover saved", Toast.LENGTH_SHORT).show()
            } else {
                SlotToast.makeText(this, "Could not load selected image", Toast.LENGTH_SHORT).show()
            }
        }
    }
}

internal fun MainActivity.resetCustomCover(romUri: String) {
    organizerWorker.execute {
        runCatching {
            CartLabelPaths.boxFile(filesDir, romUri).delete()
            CartLabelPaths.file(filesDir, romUri).delete()
        }
        runOnUiThread {
            if (isDestroyed) return@runOnUiThread
            consoleShell?.onCustomCoverUpdated(romUri)
            SlotToast.makeText(this, "Cover cleared. Run Fetch Missing Cover Art to re-download.", Toast.LENGTH_LONG).show()
        }
    }
}

internal fun MainActivity.showManageAllCollectionsDialog(onDone: () -> Unit) {
    runCatching {
        val all = CollectionsStore.loadAll(filesDir)
        if (all.isEmpty()) {
            showCreateCollectionDialog(onDone)
            return
        }
        val dialog = SlotModalDialog(
            this,
            "MANAGE COLLECTIONS",
            "Choose a collection to rename or delete (${all.size} total):",
        )
        for ((name, items) in all) {
            dialog.addButton("$name (${items.size})") {
                dialog.dismiss()
                showEditCollectionDialog(name, items.size, onDone)
            }
        }
        dialog.addButton("+ New Collection") {
            dialog.dismiss()
            showCreateCollectionDialog(onDone)
        }
        dialog.addButton("Close") { dialog.dismiss() }
        dialog.show()
    }
}

private fun MainActivity.showEditCollectionDialog(oldName: String, count: Int, onDone: () -> Unit) {
    val dialog = SlotModalDialog(
        this,
        "RENAME COLLECTION",
        "\"$oldName\" contains $count game(s). Rename or delete it:",
    )
    val input = dialog.addInput("New Name", oldName)
    dialog.addButton("Save Name") {
        val newName = input.text?.toString().orEmpty().trim()
        if (CollectionsStore.rename(filesDir, oldName, newName)) {
            SlotToast.makeText(this, "Renamed to \"$newName\"", Toast.LENGTH_SHORT).show()
            onDone()
            dialog.dismiss()
        } else {
            SlotToast.makeText(this, "Enter a unique name", Toast.LENGTH_SHORT).show()
        }
    }
    dialog.addButton("Delete Collection") {
        dialog.dismiss()
        val confirm = SlotModalDialog(
            this,
            "DELETE COLLECTION",
            "Remove collection \"$oldName\"? Your games and saves will NOT be deleted.",
        )
        confirm.addButton("Cancel") { confirm.dismiss() }
        confirm.addButton("Delete") {
            CollectionsStore.delete(filesDir, oldName)
            SlotToast.makeText(this, "Deleted \"$oldName\"", Toast.LENGTH_SHORT).show()
            onDone()
            confirm.dismiss()
        }
        confirm.show()
    }
    dialog.addButton("Back") {
        dialog.dismiss()
        showManageAllCollectionsDialog(onDone)
    }
    dialog.show()
}

internal fun MainActivity.showPlatformDisplayPresetsDialog() {
    runCatching {
        val dialog = SlotModalDialog(
            this,
            "PLATFORM DISPLAY",
            "Pick a console to customize its filter, frame, and blending:",
        )
        dialog.addButton("Turn All Filters Off") {
            NativeDisplaySettings.disableAllShaders(filesDir)
            runCatching { nativeReloadAll() }
            runCatching { nativeReloadDisplay() }
            SlotToast.makeText(this, "All filters turned off", Toast.LENGTH_SHORT).show()
            dialog.dismiss()
            showPlatformDisplayPresetsDialog()
        }
        dialog.addButton("Turn All Frames Off") {
            NativeDisplaySettings.disableAllBezels(filesDir)
            runCatching { nativeReloadAll() }
            runCatching { nativeReloadDisplay() }
            SlotToast.makeText(this, "All frames turned off", Toast.LENGTH_SHORT).show()
            dialog.dismiss()
            showPlatformDisplayPresetsDialog()
        }
        dialog.addButton("Reset All Display Defaults") {
            NativeDisplaySettings.resetAllDefaults(filesDir)
            runCatching { nativeReloadAll() }
            runCatching { nativeReloadDisplay() }
            SlotToast.makeText(this, "Display defaults restored", Toast.LENGTH_SHORT).show()
            dialog.dismiss()
            showPlatformDisplayPresetsDialog()
        }
        for (p in NativeDisplaySettings.PLATFORMS) {
            val preset = NativeDisplaySettings.readPlatform(filesDir, p)
            val shLabel = NativeDisplaySettings.labelFor(NativeDisplaySettings.shaderOptions(p), preset.shader)
            val bzLabel = NativeDisplaySettings.labelFor(NativeDisplaySettings.bezelOptions(p), preset.bezel)
            val dispName = ConsoleTheme.platformDisplayName(p)
            dialog.addButton("$dispName  ·  $shLabel / $bzLabel") {
                dialog.dismiss()
                showSinglePlatformDisplayDialog(p)
            }
        }
        dialog.addButton("Close") { dialog.dismiss() }
        dialog.show()
    }
}

private fun MainActivity.showSinglePlatformDisplayDialog(platform: String) {
    val preset = NativeDisplaySettings.readPlatform(filesDir, platform)
    val shaders = NativeDisplaySettings.shaderOptions(platform)
    val bezels = NativeDisplaySettings.bezelOptions(platform)
    val blends = NativeDisplaySettings.blendingOptions()
    val shIdx = shaders.indexOfFirst { it.id.equals(preset.shader, ignoreCase = true) }.coerceAtLeast(0)
    val bzIdx = bezels.indexOfFirst { it.id.equals(preset.bezel, ignoreCase = true) }.coerceAtLeast(0)
    val blIdx = blends.indexOfFirst { it.id.equals(preset.blending, ignoreCase = true) }.coerceAtLeast(0)

    val dialog = SlotModalDialog(
        this,
        "PLATFORM DISPLAY",
        "${ConsoleTheme.platformDisplayName(platform)} video settings (applies live in-game too):",
    )
    dialog.addChoice("FILTER (SHADER)", shaders.map { it.label }, shIdx) { idx ->
        NativeDisplaySettings.writeShader(filesDir, platform, shaders[idx].id)
        runCatching { nativeReloadAll() }
        runCatching { nativeReloadDisplay() }
    }
    dialog.addChoice("FRAME (BEZEL)", bezels.map { it.label }, bzIdx) { idx ->
        NativeDisplaySettings.writeBezel(filesDir, platform, bezels[idx].id)
        runCatching { nativeReloadAll() }
        runCatching { nativeReloadDisplay() }
    }
    dialog.addChoice("FRAME BLENDING", blends.map { it.label }, blIdx) { idx ->
        NativeDisplaySettings.writeBlending(filesDir, platform, blends[idx].id)
        runCatching { nativeReloadAll() }
        runCatching { nativeReloadDisplay() }
    }
    dialog.addButton("Back") {
        dialog.dismiss()
        showPlatformDisplayPresetsDialog()
    }
    dialog.addButton("Done") { dialog.dismiss() }
    dialog.show()
}

internal fun MainActivity.showReorderPlatformsDialog(onChanged: () -> Unit) {
    runCatching {
        val current = ConsoleStore.platformOrder(this).toMutableList()
        for (p in Systems.PLATFORMS) {
            val k = p.lowercase(Locale.ROOT)
            if (k !in current) current.add(k)
        }
        val order = current.filter { k -> Systems.PLATFORMS.any { it.equals(k, ignoreCase = true) } }.toMutableList()
        fun openAt(selectedPlatform: String?) {
            val summary = order.mapIndexed { idx, k ->
                val mark = if (k == selectedPlatform) "▸ " else "  "
                "$mark${idx + 1}. ${ConsoleTheme.platformShortName(k)}"
            }.joinToString("   ")
            val dialog = SlotModalDialog(
                this,
                "REORDER PLATFORMS",
                "Tap a platform to move it earlier or later on the home strip:\n\n$summary",
            )
            order.forEachIndexed { idx, k ->
                dialog.addButton("${idx + 1}. ${ConsoleTheme.platformDisplayName(k)}") {
                    dialog.dismiss()
                    val actions = SlotModalDialog(
                        this,
                        "REORDER PLATFORMS",
                        "Move ${ConsoleTheme.platformDisplayName(k)} (position ${idx + 1} of ${order.size}):",
                    )
                    if (idx > 0) {
                        actions.addButton("Move Up") {
                            order[idx] = order[idx - 1]
                            order[idx - 1] = k
                            ConsoleStore.setPlatformOrder(this, order)
                            onChanged()
                            actions.dismiss()
                            openAt(k)
                        }
                    }
                    if (idx < order.lastIndex) {
                        actions.addButton("Move Down") {
                            order[idx] = order[idx + 1]
                            order[idx + 1] = k
                            ConsoleStore.setPlatformOrder(this, order)
                            onChanged()
                            actions.dismiss()
                            openAt(k)
                        }
                    }
                    actions.addButton("Move to Top") {
                        order.removeAt(idx)
                        order.add(0, k)
                        ConsoleStore.setPlatformOrder(this, order)
                        onChanged()
                        actions.dismiss()
                        openAt(k)
                    }
                    actions.addButton("Back") {
                        actions.dismiss()
                        openAt(null)
                    }
                    actions.show()
                }
            }
            dialog.addButton("Reset Default Order") {
                ConsoleStore.setPlatformOrder(this, emptyList())
                onChanged()
                dialog.dismiss()
                SlotToast.makeText(this, "Platform order reset", Toast.LENGTH_SHORT).show()
            }
            dialog.addButton("Done") { dialog.dismiss() }
            dialog.show()
        }
        openAt(null)
    }
}

internal fun MainActivity.showSurpriseGameDialog(
    pool: List<RomLibrary.IndexEntry>,
    onLaunch: (RomLibrary.IndexEntry) -> Unit,
    onJump: (RomLibrary.IndexEntry) -> Unit,
) {
    if (pool.isEmpty()) return
    val pick = pool.random()
    val rawTitle = pick.displayTitle.ifBlank { pick.title }.ifBlank { pick.filename }
    val title = if (ConsoleStore.isCleanTitles(this)) com.ef50.ko.ui.TitleCleaner.clean(rawTitle) else rawTitle
    val plat = ConsoleTheme.platformDisplayName(pick.platform)
    val dialog = SlotModalDialog(
        this,
        "SURPRISE ME",
        "Random pick:\n\n$title\n($plat)",
    )
    dialog.addButton("Play Now") {
        dialog.dismiss()
        onLaunch(pick)
    }
    dialog.addButton("Roll Again") {
        dialog.dismiss()
        showSurpriseGameDialog(pool, onLaunch, onJump)
    }
    dialog.addButton("Go to Card") {
        dialog.dismiss()
        onJump(pick)
    }
    dialog.addButton("Cancel") { dialog.dismiss() }
    dialog.show()
}

internal fun MainActivity.showManageCollectionsDialog(uri: String, title: String, onDone: () -> Unit) {
    runCatching {
        val all = CollectionsStore.loadAll(filesDir)
        if (all.isEmpty()) {
            val dialog = SlotModalDialog(
                this,
                "COLLECTIONS",
                "No collections yet. Create a starter list for \"$title\"?",
            )
            for (starter in CollectionsStore.STARTER_NAMES) {
                dialog.addButton("Add to $starter") {
                    CollectionsStore.create(filesDir, starter)
                    CollectionsStore.toggleGame(filesDir, starter, uri)
                    SlotToast.makeText(this, "Added to $starter", Toast.LENGTH_SHORT).show()
                    onDone()
                    dialog.dismiss()
                }
            }
            dialog.addButton("Cancel") { dialog.dismiss() }
            dialog.show()
            return
        }
        val dialog = SlotModalDialog(this, "COLLECTIONS", "Toggle collections for \"$title\":")
        for ((name, items) in all) {
            val inside = CollectionsStore.contains(items, uri)
            dialog.addButton(if (inside) "✓ $name" else "+ $name") {
                val added = CollectionsStore.toggleGame(filesDir, name, uri)
                SlotToast.makeText(
                    this,
                    if (added) "Added to $name" else "Removed from $name",
                    Toast.LENGTH_SHORT,
                ).show()
                onDone()
                dialog.dismiss()
            }
        }
        dialog.addButton("Done") { dialog.dismiss() }
        dialog.show()
    }
}

internal fun MainActivity.cancelSleepTimerCallbacks() {
    sleepWarn5Run?.let { uiHandler.removeCallbacks(it) }; sleepWarn5Run = null
    sleepWarn1Run?.let { uiHandler.removeCallbacks(it) }; sleepWarn1Run = null
    sleepFireRun?.let { uiHandler.removeCallbacks(it) }; sleepFireRun = null
}

internal fun MainActivity.rescheduleSleepTimer() {
    cancelSleepTimerCallbacks()
    val mins = ConsoleStore.sleepTimerMinutes(this)
    if (mins <= 0 || !glGameSessionActive) {
        sleepDeadlineMs = 0L
        return
    }
    val totalMs = mins * 60_000L
    sleepDeadlineMs = android.os.SystemClock.elapsedRealtime() + totalMs
    if (mins > 5) {
        sleepWarn5Run = Runnable {
            if (!isDestroyed && glGameSessionActive) {
                SlotToast.makeText(this, "Sleep Timer: 5 minutes remaining", Toast.LENGTH_LONG).show()
            }
        }.also { uiHandler.postDelayed(it, totalMs - 5 * 60_000L) }
    }
    if (mins > 1) {
        sleepWarn1Run = Runnable {
            if (!isDestroyed && glGameSessionActive) {
                SlotToast.makeText(this, "Sleep Timer: 1 minute left, saving soon", Toast.LENGTH_LONG).show()
            }
        }.also { uiHandler.postDelayed(it, totalMs - 60_000L) }
    }
    sleepFireRun = Runnable {
        if (!isDestroyed && glGameSessionActive) {
            sleepDeadlineMs = 0L
            val lock = ConsoleStore.isSleepTimerLock(this)
            goHomeFromChord()
            if (lock) {
                runCatching {
                    val dialog = SlotModalDialog(
                        this,
                        "SLEEP TIMER",
                        "Time is up! Your game has been saved safely.\n\nGreat session — see you next time!",
                    )
                    dialog.addButton("Parent Unlock") { dialog.dismiss() }
                    dialog.show()
                }
            } else {
                SlotToast.makeText(this, "Sleep Timer finished — game saved", Toast.LENGTH_LONG).show()
            }
        }
    }.also { uiHandler.postDelayed(it, totalMs) }
}

internal fun MainActivity.currentSleepRemainingLabel(): String {
    if (sleepDeadlineMs <= 0L) return ""
    val remMs = sleepDeadlineMs - android.os.SystemClock.elapsedRealtime()
    if (remMs <= 0L) return ""
    val remMin = ((remMs + 59_999L) / 60_000L).toInt()
    return "${remMin}m left"
}

internal fun MainActivity.cancelPendingRestart() {
    pendingRestartRun?.let { uiHandler.removeCallbacks(it) }
    pendingRestartRun = null
}

internal fun MainActivity.clearPendingRelaunch() {
    cancelPendingRestart()
    pendingRelaunch = null
}

internal fun MainActivity.resetModernChordState() {
    modernSelectHeld = false
    modernStartHeld = false
    kidSettingsHoldRun?.let { uiHandler.removeCallbacks(it) }
    kidSettingsHoldRun = null
}

internal fun MainActivity.cancelPendingRomWarm() {
    pendingWarmUri = null
    warmDebounceRun?.let { uiHandler.removeCallbacks(it) }
    warmDebounceRun = null
}

internal fun MainActivity.warmRomFromConsoleUi(uri: String) {
    if (uri == pendingWarmUri || glGameSessionActive) return
    pendingWarmUri = uri
    warmDebounceRun?.let { uiHandler.removeCallbacks(it) }
    val r = Runnable {
        if (isDestroyed || glGameSessionActive || pendingWarmUri != uri) return@Runnable
        runCatching {
            romWarmWorker.execute {
                RomWarmCache.prepare(
                    applicationContext,
                    uri,
                    shouldContinue = { !isDestroyed && !glGameSessionActive && pendingWarmUri == uri },
                    superseded = { pendingWarmUri != uri },
                )
            }
        }
    }
    warmDebounceRun = r
    uiHandler.postDelayed(r, 900L)
}

internal fun MainActivity.launchGameFromConsoleUi(
    entry: RomLibrary.IndexEntry,
    fresh: Boolean,
    forceLoadState: Boolean = false,
) {
    val frame = rootFrame ?: return
    cancelPendingRomWarm()
    ConsoleStore.recordRecent(filesDir, entry.uri)
    activeGameEntry = entry
    activeGamePlatform = entry.platform
    activeGameTitle = entry.displayTitle.ifBlank { entry.title }.ifBlank { entry.filename }
    glLaunchSerial++
    glLaunchUri = entry.uri
    glLaunchStartedAt = android.os.SystemClock.uptimeMillis()
    activeGameStartedAtMs = android.os.SystemClock.elapsedRealtime()
    glGameSessionActive = true
    glGameHasStarted = false
    runCatching { nativeSetKotlinPause(false) }
    resetModernChordState()
    syncNativeUserPrefs()
    rescheduleIdleScreenTimers()
    rescheduleSleepTimer()

    val effectiveFresh = if (forceLoadState) false else (fresh || !ConsoleStore.isAutoResumeState(this))

    // Release home broadcast receivers & cached thumbnail bitmaps before starting core.
    consoleShell?.pauseSystemMonitors()
    consoleShell?.trimArtCache(clearAll = true)

    // Hide Kotlin home screen over pure black — clean transition straight into the core frame.
    frame.setBackgroundColor(0xFF000000.toInt())
    consoleShell?.visibility = View.GONE

    // Queue DirectLaunch strictly before loadGameFromSaf so Input::DirectLaunch precedes GameReady/GameError.
    runCatching { nativeResetInput() }
    nativeLaunchDirect(entry.uri, effectiveFresh)

    // Start staging/unzipping the ROM immediately in parallel with GL init.
    raLaunchPending = true
    raLaunchRequestedAt = android.os.SystemClock.elapsedRealtime()
    raPendingGameNotice = null
    loadGameFromSaf(entry.uri)

    // Lazily create and wake GLSurfaceView only when a game is actually launched.
    ensureGlSurface()
    view.surfaceView.visibility = View.VISIBLE
    view.renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
    view.onResume()
    view.queueEvent { nativePresentationResume() }
    wakeCarouselRender()

    // Start the native supervision loop for audio, launches, saves & RA.
    uiHandler.removeCallbacks(pulse)
    uiHandler.removeCallbacks(rumblePulse)
    uiHandler.post(pulse)
    uiHandler.post(rumblePulse)
}

internal fun MainActivity.abortGameLaunch(toastMessage: String? = null) {
    if (!glGameSessionActive) return
    clearPendingRelaunch()
    runCatching { nativeSetKotlinPause(false) }
    glLaunchSerial++
    glLaunchStartedAt = 0L
    glLaunchUri = null
    nativeExitGame()
    returnToConsoleUi()
    if (!toastMessage.isNullOrBlank()) {
        SlotToast.makeText(this, toastMessage, Toast.LENGTH_LONG).show()
    }
}

internal fun MainActivity.onGameLaunchAborted(rawUri: String, rawMessage: String) {
    if (!modernUiActive || !glGameSessionActive || glGameHasStarted || glLaunchUri != rawUri) return
    val concise = when {
        rawMessage.startsWith("say:") -> rawMessage.removePrefix("say:").trim()
        rawMessage.startsWith("quiet:") -> null
        else -> SlotToast.userMessage(rawMessage)
    }
    abortGameLaunch(concise)
}

internal fun MainActivity.goHomeFromChord() {
    clearPendingRelaunch()
    resetModernChordState()
    if (glGameSessionActive) {
        inGameKeyMapper?.let { rootFrame?.removeView(it) }
        inGameKeyMapper = null
        hideInGameMenu(resumeGame = false)
        if (nativeIsPlaying()) {
            nativeExitGame()
            wakeCarouselRender()
            uiHandler.postDelayed({
                if (modernUiActive && glGameSessionActive && !nativeIsPlaying()) {
                    returnToConsoleUi()
                }
            }, 1500L)
        } else {
            abortGameLaunch("Returned home")
        }
    } else {
        consoleShell?.returnHome()
    }
}

internal fun MainActivity.returnToConsoleUi() {
    val relaunch = pendingRelaunch
    pendingRelaunch = null
    cancelPendingRestart()
    cancelSleepTimerCallbacks()
    sleepDeadlineMs = 0L
    if (activeGameStartedAtMs > 0L) {
        val elapsedSec = ((android.os.SystemClock.elapsedRealtime() - activeGameStartedAtMs) / 1000L)
        val uri = activeGameEntry?.uri ?: glLaunchUri
        activeGameStartedAtMs = 0L
        if (!uri.isNullOrBlank() && elapsedSec >= 2L) {
            organizerWorker.execute {
                PlaytimeStore.recordSession(filesDir, uri, elapsedSec)
            }
        }
    }
    nativeAnalog(0, 0, 0, 0)
    runCatching { nativeResetInput() }
    drainPendingSaveFlush()
    runCatching { nativeSetKotlinPause(false) }
    hideInGameMenu(resumeGame = false)
    pendingPauseScreenshotPng = null
    activePauseBrightness = -1f
    runOnUiThread {
        runCatching {
            val lp = window.attributes
            if (lp.screenBrightness != android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE) {
                lp.screenBrightness = android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                window.attributes = lp
            }
        }
    }
    inGameKeyMapper?.let { rootFrame?.removeView(it) }
    inGameKeyMapper = null

    glGameSessionActive = false
    glGameHasStarted = false
    glLaunchStartedAt = 0L
    glLaunchUri = null
    resetModernChordState()
    activeGameEntry = null
    activeGamePlatform = null
    activeGameTitle = ""

    uiHandler.removeCallbacks(pulse)
    uiHandler.removeCallbacks(rumblePulse)
    stopRumble()
    stopAudio()

    if (hasView) {
        view.onPause()
        view.surfaceView.visibility = View.GONE
    }
    if (relaunch != null) {
        // Keep pure black background and hide home screen during seamless relaunch/slot load.
        rootFrame?.setBackgroundColor(0xFF000000.toInt())
        if (relaunch.loadSlot != null) {
            val (target, slotIdx) = relaunch.loadSlot
            organizerWorker.execute {
                val staged = SaveSlotManager.stageSlotForLoad(filesDir, target, slotIdx)
                runOnUiThread {
                    if (isDestroyed) return@runOnUiThread
                    if (staged) {
                        launchGameFromConsoleUi(relaunch.entry, fresh = false, forceLoadState = true)
                    } else {
                        SlotToast.makeText(this, "Slot $slotIdx is empty.", Toast.LENGTH_SHORT).show()
                        rootFrame?.setBackgroundColor(ConsoleTheme.bg)
                        consoleShell?.apply {
                            refreshState()
                            visibility = View.VISIBLE
                            if (resumed) resumeSystemMonitors()
                            requestFocus()
                        }
                        rescheduleIdleScreenTimers()
                        immersive()
                    }
                }
            }
        } else {
            uiHandler.post {
                if (!isDestroyed) launchGameFromConsoleUi(relaunch.entry, fresh = relaunch.fresh)
            }
        }
        return
    }
    rootFrame?.setBackgroundColor(ConsoleTheme.bg)
    consoleShell?.apply {
        refreshState()
        visibility = View.VISIBLE
        if (resumed) resumeSystemMonitors()
        requestFocus()
    }
    rescheduleIdleScreenTimers()
    immersive()
}

internal fun MainActivity.showInGameMenu() {
    val frame = rootFrame ?: return
    if (inGameMenu != null || inGameKeyMapper != null) return
    pendingPauseScreenshotPng = null
    if (hasView && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
        val sv = view.surfaceView
        if (sv.width > 0 && sv.height > 0) {
            runCatching {
                val snap = android.graphics.Bitmap.createBitmap(240, 180, android.graphics.Bitmap.Config.RGB_565)
                android.view.PixelCopy.request(sv, snap, { code ->
                    if (code == android.view.PixelCopy.SUCCESS) {
                        organizerWorker.execute {
                            val bytes = runCatching {
                                val out = java.io.ByteArrayOutputStream()
                                snap.compress(android.graphics.Bitmap.CompressFormat.PNG, 85, out)
                                out.toByteArray()
                            }.getOrNull()
                            snap.recycle()
                            pendingPauseScreenshotPng = bytes
                        }
                    } else {
                        snap.recycle()
                    }
                }, uiHandler)
            }
        }
    }
    runCatching { nativeSetKotlinPause(true) }
    if (hasView) {
        view.queueEvent { nativeSuspend() }
        view.renderMode = GLSurfaceView.RENDERMODE_WHEN_DIRTY
        view.requestRender()
    }
    uiHandler.removeCallbacks(rumblePulse)
    stopRumble()
    stopAudio()
    val restartEntry = activeGameEntry
    val activeUri = restartEntry?.uri ?: glLaunchUri
    val activeTarget = activeUri?.let { activeTargets[it] }
    val slotDigest = activeTarget?.romIdentity
    val slotCoreLower = activeTarget?.let { RetroArchStorage.coreLower(it.core) }
    val displayPlatKey = activeGamePlatform?.lowercase(Locale.ROOT)
        ?.takeIf { it in NativeDisplaySettings.PLATFORMS }
    val displayPreset = displayPlatKey?.let { NativeDisplaySettings.readPlatform(filesDir, it) }
    val pauseShaders = displayPlatKey?.let { NativeDisplaySettings.shaderOptions(it) }.orEmpty()
    val pauseBezels = displayPlatKey?.let { NativeDisplaySettings.bezelOptions(it) }.orEmpty()
    val pauseShaderIdx = displayPreset?.let { p ->
        pauseShaders.indexOfFirst { it.id.equals(p.shader, ignoreCase = true) }.coerceAtLeast(0)
    } ?: 0
    val pauseBezelIdx = displayPreset?.let { p ->
        pauseBezels.indexOfFirst { it.id.equals(p.bezel, ignoreCase = true) }.coerceAtLeast(0)
    } ?: 0
    val defaultShaderId = displayPlatKey?.let { NativeDisplaySettings.defaultShader(it) }
    val defaultBezelId = displayPlatKey?.let { NativeDisplaySettings.defaultBezel(it) }
    val pauseDefaultShaderIdx = if (defaultShaderId != null) {
        pauseShaders.indexOfFirst { it.id.equals(defaultShaderId, ignoreCase = true) }
    } else -1
    val pauseDefaultBezelIdx = if (defaultBezelId != null) {
        pauseBezels.indexOfFirst { it.id.equals(defaultBezelId, ignoreCase = true) }
    } else -1
    val menu = InGameMenuOverlay(
        context = this,
        gameTitle = activeGameTitle,
        platform = activeGamePlatform,
        sleepTimerLabel = currentSleepRemainingLabel(),
        initialBrightness = activePauseBrightness,
        initialMuted = gameAudioMuted,
        initialVideoMode = runCatching { nativeGetVideoMode() }.getOrDefault(0),
        shaderOptions = pauseShaders.map { it.label },
        initialShaderIdx = pauseShaderIdx,
        defaultShaderIdx = pauseDefaultShaderIdx,
        bezelOptions = pauseBezels.map { it.label },
        initialBezelIdx = pauseBezelIdx,
        defaultBezelIdx = pauseDefaultBezelIdx,
        initialActiveCheatCount = runCatching { nativeActiveCheatCount() }.getOrDefault(0),
        onResume = { hideInGameMenu() },
        onRestartGame = if (restartEntry != null) {
            {
                cancelPendingRestart()
                pendingRelaunch = PendingRelaunch(restartEntry, fresh = true, loadSlot = null)
                hideInGameMenu(resumeGame = true)
                nativeExitGame()
                wakeCarouselRender()
                val fallback = Runnable {
                    pendingRestartRun = null
                    if (!isDestroyed && modernUiActive && pendingRelaunch != null) {
                        returnToConsoleUi()
                    }
                }
                pendingRestartRun = fallback
                uiHandler.postDelayed(fallback, 900L)
            }
        } else null,
        onListSlots = if (slotDigest != null && slotCoreLower != null) {
            { SaveSlotManager.listSlots(filesDir, slotDigest, slotCoreLower) }
        } else null,
        onSaveSlot = if (activeTarget != null && slotDigest != null && slotCoreLower != null) {
            { slotIdx, onDone ->
                SlotToast.makeText(this, "Saving to Slot $slotIdx…", Toast.LENGTH_SHORT).show()
                organizerWorker.execute {
                    val ok = SaveSlotManager.saveSlot(filesDir, activeTarget, slotIdx, pendingPauseScreenshotPng)
                    val updated = SaveSlotManager.listSlots(filesDir, slotDigest, slotCoreLower)
                    runOnUiThread {
                        if (!isDestroyed) {
                            onDone(updated)
                            val msg = if (ok) "Saved to Slot $slotIdx" else "No active state yet. Play a moment first."
                            SlotToast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
        } else null,
        onLoadSlot = if (restartEntry != null && activeTarget != null) {
            { slotIdx ->
                SlotToast.makeText(this, "Loading Slot $slotIdx…", Toast.LENGTH_SHORT).show()
                organizerWorker.execute {
                    val exists = SaveSlotManager.hasSlot(filesDir, activeTarget, slotIdx)
                    runOnUiThread {
                        if (isDestroyed || !exists) {
                            if (!isDestroyed) SlotToast.makeText(this, "Slot $slotIdx is empty.", Toast.LENGTH_SHORT).show()
                            return@runOnUiThread
                        }
                        cancelPendingRestart()
                        pendingRelaunch = PendingRelaunch(restartEntry, fresh = false, loadSlot = activeTarget to slotIdx)
                        hideInGameMenu(resumeGame = true)
                        nativeExitGame()
                        wakeCarouselRender()
                        val fallback = Runnable {
                            pendingRestartRun = null
                            if (!isDestroyed && modernUiActive && pendingRelaunch != null) {
                                returnToConsoleUi()
                            }
                        }
                        pendingRestartRun = fallback
                        uiHandler.postDelayed(fallback, 900L)
                    }
                }
            }
        } else null,
        onDeleteSlot = if (slotDigest != null && slotCoreLower != null) {
            { slotIdx, onDone ->
                organizerWorker.execute {
                    SaveSlotManager.deleteSlot(filesDir, slotDigest, slotCoreLower, slotIdx)
                    val updated = SaveSlotManager.listSlots(filesDir, slotDigest, slotCoreLower)
                    runOnUiThread {
                        if (!isDestroyed) {
                            onDone(updated)
                            SlotToast.makeText(this, "Slot $slotIdx deleted", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
        } else null,
        onLoadCheats = { onDone ->
            organizerWorker.execute {
                val sources = parseCheatsJson(runCatching { nativeListCheatsJson() }.getOrDefault(""))
                runOnUiThread {
                    if (!isDestroyed) onDone(sources)
                }
            }
        },
        onRefreshCheats = { onDone ->
            organizerWorker.execute {
                val sources = parseCheatsJson(runCatching { nativeRefreshCheatsJson() }.getOrDefault(""))
                runOnUiThread {
                    if (!isDestroyed) onDone(sources)
                }
                if (sources.isEmpty()) {
                    val plat = activeGamePlatform
                    val entry = activeGameEntry
                    val title = activeGameTitle
                    if (!plat.isNullOrBlank()) {
                        val platDir = Systems.row(plat)?.platform ?: plat
                        val stem = entry?.filename?.substringBeforeLast('.')?.ifBlank { title } ?: title
                        val neoSet = entry?.neoSet?.ifBlank { stem } ?: stem
                        cheatWorker.execute {
                            val ok = runCatching {
                                CheatDownloader.downloadSingleGame(filesDir, cacheDir, platDir, stem, neoSet)
                            }.getOrDefault(false)
                            if (ok && !isDestroyed) {
                                if (platDir == Systems.ARCADE || platDir == Systems.NEOGEO) {
                                    runOnUiThread {
                                        if (!isDestroyed) {
                                            SlotToast.makeText(
                                                this,
                                                "Downloaded cheats for $title (restart game to load)",
                                                Toast.LENGTH_LONG,
                                            ).show()
                                        }
                                    }
                                } else {
                                    val refreshed = parseCheatsJson(
                                        runCatching { nativeRefreshCheatsJson() }.getOrDefault("")
                                    )
                                    runOnUiThread {
                                        if (!isDestroyed) {
                                            inGameMenu?.applyRefreshedCheats(refreshed)
                                            SlotToast.makeText(
                                                this,
                                                "Downloaded cheats for $title",
                                                Toast.LENGTH_SHORT,
                                            ).show()
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        onToggleCheat = { desc, code ->
            val on = runCatching { nativeToggleCheat(desc, code) }.getOrDefault(false)
            if (hasView) view.requestRender()
            on
        },
        onClearCheats = {
            runCatching { nativeClearCheats() }
            if (hasView) view.requestRender()
        },
        onVideoModeChanged = { mode ->
            runCatching { nativeSetVideoMode(mode) }
            if (hasView) view.requestRender()
        },
        onShaderChanged = if (displayPlatKey != null && pauseShaders.isNotEmpty()) {
            { idx ->
                NativeDisplaySettings.writeShader(filesDir, displayPlatKey, pauseShaders[idx].id)
                runCatching { nativeReloadDisplay() }
                if (hasView) view.requestRender()
            }
        } else null,
        onBezelChanged = if (displayPlatKey != null && pauseBezels.isNotEmpty()) {
            { idx ->
                NativeDisplaySettings.writeBezel(filesDir, displayPlatKey, pauseBezels[idx].id)
                runCatching { nativeReloadDisplay() }
                if (hasView) view.requestRender()
            }
        } else null,
        onBrightnessChanged = { fraction ->
            activePauseBrightness = fraction
            idleDimAnim?.cancel()
            idleDimAnim = null
            idleScreenState = 0
            runCatching {
                val lp = window.attributes
                lp.screenBrightness = if (fraction < 0f) {
                    android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                } else fraction.coerceIn(0.05f, 1.0f)
                window.attributes = lp
            }
            rescheduleIdleScreenTimers()
        },
        onToggleMute = {
            gameAudioMuted = !gameAudioMuted
            gameAudioMuted
        },
        onOpenKeyMapper = {
            hideInGameMenu(resumeGame = false)
            val mapper = KeyMapperOverlay(
                context = this,
                keyEngine = keyEngine,
                initialScope = activeGamePlatform ?: ConsoleKeyEngine.GLOBAL_SCOPE,
                onClose = {
                    inGameKeyMapper?.let { frame.removeView(it) }
                    inGameKeyMapper = null
                    showInGameMenu()
                },
            )
            inGameKeyMapper = mapper
            mapper.setPadding(0, 0, 0, lastVisibleNavBottom)
            frame.addView(mapper, FrameLayout.LayoutParams(-1, -1))
        },
        onSaveAndExit = {
            hideInGameMenu(resumeGame = true)
            nativeExitGame()
            wakeCarouselRender()
            // Fallback return if core was still loading
            uiHandler.postDelayed({
                if (modernUiActive && glGameSessionActive && !nativeIsPlaying()) {
                    returnToConsoleUi()
                }
            }, 900L)
        },
    )
    inGameMenu = menu
    menu.setPadding(0, 0, 0, lastVisibleNavBottom)
    frame.addView(menu, FrameLayout.LayoutParams(-1, -1))
    rescheduleIdleScreenTimers()
}

    private fun parseCheatsJson(raw: String): List<InGameMenuOverlay.CheatSource> = runCatching {
        val obj = JSONObject(raw)
        val arr = obj.optJSONArray("sources") ?: org.json.JSONArray()
        val out = ArrayList<InGameMenuOverlay.CheatSource>()
        for (i in 0 until arr.length()) {
            val s = arr.optJSONObject(i) ?: continue
            val label = s.optString("label", "Cheats")
            val cArr = s.optJSONArray("cheats") ?: continue
            val list = ArrayList<InGameMenuOverlay.CheatEntry>(cArr.length())
            for (j in 0 until cArr.length()) {
                val c = cArr.optJSONObject(j) ?: continue
                val desc = c.optString("desc")
                val code = c.optString("code")
                if (desc.isNotBlank() && code.isNotBlank()) {
                    list.add(InGameMenuOverlay.CheatEntry(desc, code, c.optBoolean("on", false)))
                }
            }
            if (list.isNotEmpty()) out.add(InGameMenuOverlay.CheatSource(label, list))
        }
        out
    }.getOrDefault(emptyList())

internal fun MainActivity.hideInGameMenu(resumeGame: Boolean = true) {
    inGameMenu?.let { rootFrame?.removeView(it) }
    inGameMenu = null
    if (resumeGame && glGameSessionActive && hasView) {
        runCatching { nativeSetKotlinPause(false) }
        view.renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        view.queueEvent { nativePresentationResume() }
        wakeCarouselRender()
        uiHandler.removeCallbacks(rumblePulse)
        uiHandler.post(rumblePulse)
        rescheduleIdleScreenTimers()
    }
}

/** Route hardware KeyEvents through the universal ConsoleKeyEngine when Modern UI is active. */
internal fun MainActivity.handleModernKey(keyCode: Int, event: KeyEvent, pressed: Boolean): Boolean {
    if (!modernUiActive) return false
    // 1. Live Key Detector / Mapper captures EVERY physical keyCode and scanCode (including raw 753/754)
    if (keyEngine.captureKeyEvent(event)) return true

    // 2. Swallow duplicate Android stick-to-DPAD fallback events right after raw axis D-pad edges
    if ((event.flags and KeyEvent.FLAG_FALLBACK) != 0 &&
        keyCode in MainActivity.DPAD_KEYS && keyEngine.isRecentAxisDpad()
    ) {
        return true
    }

    // 3. Configurable Ayaneo Space / learned extra key
    val isSpaceKey = keyEngine.isSpaceOrExtraKey(this, keyCode, event)
    val spaceAction = if (isSpaceKey) ConsoleStore.spaceKeyAction(this) else SpaceKeyAction.SELECT
    if (isSpaceKey && spaceAction == SpaceKeyAction.DISABLED) return true
    if (isSpaceKey && spaceAction != SpaceKeyAction.SELECT) {
        if (pressed && event.repeatCount == 0) {
            when (spaceAction) {
                SpaceKeyAction.PAUSE_MENU, SpaceKeyAction.SETTINGS -> {
                    if (glGameSessionActive) {
                        if (inGameMenu != null) hideInGameMenu() else showInGameMenu()
                    } else {
                        if (consoleShell?.hasModalOpen() == true) {
                            consoleShell?.toggleSettings()
                        } else if (ConsoleStore.isKidSafeMode(this)) {
                            SlotToast.makeText(
                                this,
                                "Kid-Safe Mode: Hold START (1.5s) for Settings",
                                Toast.LENGTH_SHORT,
                            ).show()
                        } else {
                            consoleShell?.openSettings()
                        }
                    }
                }
                SpaceKeyAction.SEARCH -> {
                    if (glGameSessionActive) {
                        if (inGameMenu != null) hideInGameMenu() else showInGameMenu()
                    } else {
                        consoleShell?.openSearchFromExternal()
                    }
                }
                SpaceKeyAction.EXIT_GAME -> {
                    if (glGameSessionActive) goHomeFromChord()
                }
                else -> {}
            }
        }
        return true
    }

    val effectiveCode = if (isSpaceKey) KeyEvent.KEYCODE_BUTTON_SELECT else keyCode
    val trigger = KeyTrigger.fromKeyEvent(effectiveCode, if (isSpaceKey) 0 else event.scanCode)

    // Track START and SELECT regardless of press order so START+SELECT always goes Home.
    if (effectiveCode == KeyEvent.KEYCODE_BUTTON_SELECT) {
        modernSelectHeld = pressed
    } else if (effectiveCode == KeyEvent.KEYCODE_BUTTON_START) {
        modernStartHeld = pressed
    }
    if (pressed && event.repeatCount == 0 && modernSelectHeld && modernStartHeld) {
        goHomeFromChord()
        return true
    }

    // Escape hatch while a core launch is still starting / hanging.
    if (glGameSessionActive && !glGameHasStarted && !nativeIsPlaying() &&
        pressed && event.repeatCount == 0 &&
        effectiveCode in setOf(KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_MODE)
    ) {
        abortGameLaunch("Launch cancelled")
        return true
    }

    // 4. Active in-game overlays
    inGameMenu?.let { menu ->
        if (pressed && event.repeatCount == 0) {
            val swap = ConsoleStore.isSwapAb(this)
            val menuCode = if (swap) when (effectiveCode) {
                KeyEvent.KEYCODE_BUTTON_A -> KeyEvent.KEYCODE_BUTTON_B
                KeyEvent.KEYCODE_BUTTON_B -> KeyEvent.KEYCODE_BUTTON_A
                else -> effectiveCode
            } else effectiveCode
            menu.handleKey(menuCode)
        }
        return true
    }
    if (inGameKeyMapper != null) return true

    // 5. Browsing the zero-GL Kotlin home screen
    val shell = consoleShell
    if (!glGameSessionActive && shell != null) {
        if (shell.isSearchFocused()) {
            if (pressed && effectiveCode in setOf(
                    KeyEvent.KEYCODE_BACK,
                    KeyEvent.KEYCODE_BUTTON_B,
                    KeyEvent.KEYCODE_DPAD_DOWN,
                    KeyEvent.KEYCODE_DPAD_UP,
                    KeyEvent.KEYCODE_ENTER,
                    KeyEvent.KEYCODE_BUTTON_L1,
                    KeyEvent.KEYCODE_BUTTON_R1,
                    KeyEvent.KEYCODE_BUTTON_L2,
                    KeyEvent.KEYCODE_BUTTON_SELECT,
                    KeyEvent.KEYCODE_BUTTON_START,
                    KeyEvent.KEYCODE_BUTTON_A,
                )
            ) {
                shell.handleKeyCode(effectiveCode)
                return true
            }
            return false // let EditText handle typing
        }
        if (!pressed) {
            if (effectiveCode == KeyEvent.KEYCODE_BUTTON_START || effectiveCode == KeyEvent.KEYCODE_BUTTON_MODE) {
                kidSettingsHoldRun?.let { uiHandler.removeCallbacks(it) }
                kidSettingsHoldRun = null
            }
            return true
        }
        // Allow smooth D-pad hold repeat on the home grid & overlays
        if (effectiveCode in setOf(
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT,
                KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN,
            )
        ) {
            return shell.handleKeyCode(effectiveCode)
        }
        if (event.repeatCount > 0) return true
        val swap = ConsoleStore.isSwapAb(this)
        val action = keyEngine.matchUiAction(trigger, swapAb = swap)
        // Kid-Safe Mode: require holding START for 1.5s to open Settings from the Home grid.
        if (action == ConsoleAction.MENU && !shell.hasModalOpen() && ConsoleStore.isKidSafeMode(this)) {
            kidSettingsHoldRun?.let { uiHandler.removeCallbacks(it) }
            val holdRun = Runnable {
                kidSettingsHoldRun = null
                if (!isDestroyed && !glGameSessionActive && !shell.hasModalOpen()) {
                    shell.openSettings()
                }
            }
            kidSettingsHoldRun = holdRun
            uiHandler.postDelayed(holdRun, 1500L)
            SlotToast.makeText(this, "Kid-Safe Mode: Hold START (1.5s) for Settings", Toast.LENGTH_SHORT).show()
            return true
        }
        if (action != null && shell.handleAction(action)) return true
        return shell.handleKeyCode(effectiveCode)
    }

    // 6. Actively playing a retro game: SELECT/Space combos, hotkeys, and per-platform remaps
    if (glGameSessionActive) {
        if (effectiveCode == KeyEvent.KEYCODE_BUTTON_SELECT) {
            if (isSpaceKey) {
                // Send directly as Player 1 SELECT (never dropped due to separate keypad deviceId!)
                EmulationDiagnostics.input(keyCode, pressed, event, KeyEvent.KEYCODE_BUTTON_SELECT)
                wakeCarouselRender()
                nativeKey(KeyEvent.KEYCODE_BUTTON_SELECT, pressed)
                return true
            }
            return false
        }
        val inGameAction = keyEngine.matchInGameAction(trigger)
        when (inGameAction) {
            ConsoleAction.FAST_FORWARD -> {
                EmulationDiagnostics.input(keyCode, pressed, event, KeyEvent.KEYCODE_BUTTON_R2)
                wakeCarouselRender()
                sendKey(event, KeyEvent.KEYCODE_BUTTON_R2, pressed, fromStick(event))
                return true
            }
            ConsoleAction.REWIND -> {
                EmulationDiagnostics.input(keyCode, pressed, event, KeyEvent.KEYCODE_BUTTON_L2)
                wakeCarouselRender()
                sendKey(event, KeyEvent.KEYCODE_BUTTON_L2, pressed, fromStick(event))
                return true
            }
            else -> {}
        }
        if (pressed && event.repeatCount == 0) {
            if (modernSelectHeld && effectiveCode == KeyEvent.KEYCODE_BUTTON_X) {
                modernSelectHeld = false
                showInGameMenu()
                return true
            }
            when (inGameAction) {
                ConsoleAction.PAUSE_MENU -> {
                    showInGameMenu()
                    return true
                }
                ConsoleAction.EXIT_GAME -> {
                    goHomeFromChord()
                    return true
                }
                else -> {}
            }
        }
        val mapped = keyEngine.remapForPlatform(activeGamePlatform, trigger, effectiveCode)
        if (mapped != keyCode && readsKey(mapped)) {
            EmulationDiagnostics.input(keyCode, pressed, event, mapped)
            wakeCarouselRender()
            sendKey(event, mapped, pressed, fromStick(event))
            return true
        }
        if (effectiveCode == KeyEvent.KEYCODE_BUTTON_R2 &&
            trigger.id !in keyEngine.globalTriggers(ConsoleAction.FAST_FORWARD)
        ) {
            return true
        }
        if (effectiveCode == KeyEvent.KEYCODE_BUTTON_L2 &&
            trigger.id !in keyEngine.globalTriggers(ConsoleAction.REWIND)
        ) {
            return true
        }
    }
    return false
}

/** Route analog MotionEvent axes (hat D-pad, sticks, L2/R2/Brake/Gas) via ConsoleKeyEngine. */
internal fun MainActivity.handleModernMotion(event: MotionEvent): Boolean {
    if (!modernUiActive || event.action != MotionEvent.ACTION_MOVE) return false
    if (glGameSessionActive && inGameMenu == null && inGameKeyMapper == null) {
        val dz = ConsoleStore.analogDeadzoneFloat(this)
        fun scaleAxis(raw: Float): Int {
            val mag = kotlin.math.abs(raw)
            if (mag < dz) return 0
            val norm = ((mag - dz) / (1f - dz)).coerceIn(0f, 1f)
            return (kotlin.math.sign(raw) * norm * 32767f).toInt()
        }
        val lx = scaleAxis(event.getAxisValue(MotionEvent.AXIS_X))
        val ly = scaleAxis(event.getAxisValue(MotionEvent.AXIS_Y))
        val rx = scaleAxis(event.getAxisValue(MotionEvent.AXIS_Z))
        val ry = scaleAxis(event.getAxisValue(MotionEvent.AXIS_RZ))
        nativeAnalog(lx, ly, rx, ry)
    }
    val edges = keyEngine.extractAxisEdges(event)
    if (edges.isEmpty()) return false

    val capture = keyEngine.captureListener
    if (capture != null) {
        val deviceName = event.device?.name ?: "Built-in"
        for ((axisTrigger, down) in edges) {
            capture(
                com.ef50.ko.input.CapturedInput(
                    trigger = axisTrigger,
                    keyCode = 0,
                    scanCode = 0,
                    deviceId = event.deviceId,
                    deviceName = deviceName,
                    pressed = down,
                )
            )
        }
        return true
    }

    // In-game menu overlay navigation
    inGameMenu?.let { menu ->
        for ((axisTrigger, down) in edges) {
            if (!down) continue
            val code = keyEngine.remapForPlatform(null, axisTrigger, 0)
            if (code != 0) menu.handleKey(code)
        }
        return true
    }

    // Kotlin home screen navigation + analog L2/R2 search/jump
    val shell = consoleShell
    if (!glGameSessionActive && shell != null) {
        for ((axisTrigger, down) in edges) {
            if (!down) continue
            val action = keyEngine.matchUiAction(axisTrigger, swapAb = ConsoleStore.isSwapAb(this))
            if (action != null && shell.handleAction(action)) continue
            val code = keyEngine.remapForPlatform(null, axisTrigger, 0)
            if (code != 0) shell.handleKeyCode(code)
        }
        return true
    }

    // In-game analog trigger/hat/stick remapping
    if (glGameSessionActive) {
        val stickToDpad = ConsoleStore.isLeftStickDpadIn2d(this)
        val ffTriggers = keyEngine.globalTriggers(ConsoleAction.FAST_FORWARD)
        val rwTriggers = keyEngine.globalTriggers(ConsoleAction.REWIND)
        for ((axisTrigger, down) in edges) {
            val isLeftStick = axisTrigger.axis in setOf(MotionEvent.AXIS_X, MotionEvent.AXIS_Y)
            if (isLeftStick && !stickToDpad) continue
            when (keyEngine.matchInGameAction(axisTrigger)) {
                ConsoleAction.FAST_FORWARD -> {
                    sendKey(event, KeyEvent.KEYCODE_BUTTON_R2, down, stick = false)
                    continue
                }
                ConsoleAction.REWIND -> {
                    sendKey(event, KeyEvent.KEYCODE_BUTTON_L2, down, stick = false)
                    continue
                }
                ConsoleAction.PAUSE_MENU -> {
                    if (down) showInGameMenu()
                    continue
                }
                ConsoleAction.EXIT_GAME -> {
                    if (down) goHomeFromChord()
                    continue
                }
                else -> {}
            }
            val mapped = keyEngine.remapForPlatform(activeGamePlatform, axisTrigger, 0)
            val isR2Axis = axisTrigger.axis in setOf(MotionEvent.AXIS_RTRIGGER, MotionEvent.AXIS_GAS)
            val isL2Axis = axisTrigger.axis in setOf(MotionEvent.AXIS_LTRIGGER, MotionEvent.AXIS_BRAKE)
            if (isR2Axis && axisTrigger.id !in ffTriggers && mapped == KeyEvent.KEYCODE_BUTTON_R2) continue
            if (isL2Axis && axisTrigger.id !in rwTriggers && mapped == KeyEvent.KEYCODE_BUTTON_L2) continue
            if (mapped != 0) {
                sendKey(event, mapped, down, stick = isLeftStick)
            }
        }
        return true
    }
    return false
}

internal fun MainActivity.showHiddenAppsDialog(onChanged: () -> Unit) {
    val hidden = ConsoleStore.hiddenApps(this).toList()
    if (hidden.isEmpty()) {
        SlotToast.makeText(this, "No hidden apps.", Toast.LENGTH_SHORT).show()
        return
    }
    val pm = packageManager
    val dialog = SlotModalDialog(this, "HIDDEN APPS", "Select an app to unhide it:")
    dialog.addButton("Unhide All Apps (${hidden.size})") {
        ConsoleStore.clearHiddenApps(this)
        onChanged()
        SlotToast.makeText(this, "Unhid all apps.", Toast.LENGTH_SHORT).show()
        dialog.dismiss()
    }
    for (id in hidden) {
        val pkg = id.removePrefix("android://")
        val label = runCatching {
            pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
        }.getOrDefault(pkg)
        dialog.addButton("$label  (Unhide)") {
            ConsoleStore.unhideApp(this, id)
            onChanged()
            SlotToast.makeText(this, "Unhid $label", Toast.LENGTH_SHORT).show()
            dialog.dismiss()
            if (ConsoleStore.hiddenApps(this).isNotEmpty()) {
                showHiddenAppsDialog(onChanged)
            }
        }
    }
    dialog.addButton("Close") { dialog.dismiss() }
    dialog.show()
}
