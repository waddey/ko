package com.ef50.ko

import com.ef50.ko.input.ConsoleAction
import com.ef50.ko.input.ConsoleKeyEngine
import com.ef50.ko.ui.AppLanguage
import com.ef50.ko.ui.AppStrings
import com.ef50.ko.ui.ConsoleStore
import com.ef50.ko.ui.ConsoleTheme
import com.ef50.ko.ui.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V140BetaFeaturesTest {
    @Test
    fun newPlatformsRegisteredInSystemsTable() {
        val arcade = Systems.row(Systems.ARCADE)
        val atari = Systems.row(Systems.ATARI2600)
        val sega32x = Systems.row(Systems.SEGA32X)
        assertNotNull(arcade)
        assertNotNull(atari)
        assertNotNull(sega32x)

        assertEquals(listOf("fbneo", "fbneo"), arcade!!.cores)
        assertEquals(listOf("stella2014", "stella2014"), atari!!.cores)
        assertEquals(listOf("picodrive", "picodrive"), sega32x!!.cores)

        assertEquals(Systems.ATARI2600, Systems.platformFor("a26"))
        assertEquals(Systems.SEGA32X, Systems.platformFor("32x"))
        // Mega Drive .bin default stays unchanged
        assertEquals(Systems.MD, Systems.platformFor("bin"))

        // Core folder resolution keeps Atari 2600 .bin and Mega Drive .bin separate
        assertEquals("Stella 2014", Systems.coreFolder("stella2014", "bin"))
        assertEquals("Stella 2014", Systems.coreFolder("stella2014", "a26"))
        assertEquals("Genesis Plus GX", Systems.coreFolder("genesis_plus_gx", "bin"))
        assertEquals("PicoDrive", Systems.coreFolder("picodrive", "32x"))
        assertEquals("FinalBurn Neo", Systems.coreFolder("fbneo", "zip"))
    }

    @Test
    fun arcadeBiosZipsFilteredOut() {
        for (bios in listOf("neogeo.zip", "aes.zip", "pgm.zip", "qsound.zip", "qsound_hle.zip", "skns.zip")) {
            assertTrue("Expected BIOS to be filtered: $bios", Systems.isArcadeBios(bios))
        }
        for (game in listOf("sf2.zip", "ffight.zip", "dino.zip", "mvsc.zip", "mslug.zip")) {
            assertFalse("Expected game NOT to be filtered: $game", Systems.isArcadeBios(game))
        }
    }

    @Test
    fun romLibraryAllowsNewPlatformDirectories() {
        val allowed = listOf("arcade", "fbneo", "fba", "mame", "cps", "cps1", "cps2", "cps3", "atari2600", "sega32x", "sega32xjp", "sega32xna")
        for (dir in allowed) {
            assertFalse("Folder should NOT be ignored: $dir", dir in RomLibrary.OTHER_SYSTEM_DIRECTORIES)
        }
    }

    @Test
    fun monoAndTerminalThemesApplyCleanly() {
        ConsoleTheme.applyTheme(ThemeMode.MONO)
        assertEquals(ThemeMode.MONO, ConsoleTheme.currentTheme)
        assertEquals(ConsoleTheme.accent, ConsoleTheme.platformAccent(Systems.NES))
        assertEquals(ConsoleTheme.accent, ConsoleTheme.platformAccent(Systems.ARCADE))
        val monoBg = ConsoleTheme.bg
        val r = (monoBg shr 16) and 0xFF
        val g = (monoBg shr 8) and 0xFF
        val b = monoBg and 0xFF
        assertTrue("Mono bg must be neutral grayscale", r == g && g == b)

        ConsoleTheme.applyTheme(ThemeMode.TERMINAL)
        assertEquals(ThemeMode.TERMINAL, ConsoleTheme.currentTheme)
        assertEquals(ConsoleTheme.accent, ConsoleTheme.platformAccent(Systems.ATARI2600))
        val termAccent = ConsoleTheme.accent
        val tr = (termAccent shr 16) and 0xFF
        val tg = (termAccent shr 8) and 0xFF
        val tb = termAccent and 0xFF
        assertTrue("Terminal accent must be phosphor green", tg > tr && tg > tb)
        assertNotEquals(monoBg, ConsoleTheme.bg)

        // Restore default theme for subsequent tests
        ConsoleTheme.applyTheme(ThemeMode.DARK)
    }

    @Test
    fun appStringsLocaleResolutionAndCompleteness() {
        assertEquals(AppLanguage.EN, AppStrings.resolveLanguage(AppLanguage.SYSTEM, "en-US"))
        assertEquals(AppLanguage.ES, AppStrings.resolveLanguage(AppLanguage.SYSTEM, "es-MX"))
        assertEquals(AppLanguage.FR, AppStrings.resolveLanguage(AppLanguage.SYSTEM, "fr_FR"))
        assertEquals(AppLanguage.DE, AppStrings.resolveLanguage(AppLanguage.SYSTEM, "de-DE"))
        assertEquals(AppLanguage.PT, AppStrings.resolveLanguage(AppLanguage.SYSTEM, "pt-BR"))
        assertEquals(AppLanguage.IT, AppStrings.resolveLanguage(AppLanguage.SYSTEM, "it-IT"))
        assertEquals(AppLanguage.JA, AppStrings.resolveLanguage(AppLanguage.SYSTEM, "ja-JP"))
        assertEquals(AppLanguage.KO, AppStrings.resolveLanguage(AppLanguage.SYSTEM, "ko-KR"))
        assertEquals(AppLanguage.ZH, AppStrings.resolveLanguage(AppLanguage.SYSTEM, "zh-Hans"))
        assertEquals(AppLanguage.RU, AppStrings.resolveLanguage(AppLanguage.SYSTEM, "ru-RU"))
        // Unsupported system locales fall back to English
        assertEquals(AppLanguage.EN, AppStrings.resolveLanguage(AppLanguage.SYSTEM, "ar-EG"))
        assertEquals(AppLanguage.EN, AppStrings.resolveLanguage(AppLanguage.SYSTEM, "th-TH"))
        assertEquals(AppLanguage.EN, AppStrings.resolveLanguage(AppLanguage.SYSTEM, "xx-ZZ"))
        // Explicit override always wins
        assertEquals(AppLanguage.JA, AppStrings.resolveLanguage(AppLanguage.JA, "en-US"))

        // Every supported language returns non-empty values for every key
        val keys = AppStrings.allKeys()
        assertTrue(keys.isNotEmpty())
        for (lang in AppLanguage.entries.filter { it != AppLanguage.SYSTEM }) {
            for (k in keys) {
                val v = AppStrings.t(k, lang)
                assertTrue("Empty translation for $lang.$k", v.isNotBlank() && v != k)
            }
        }
    }

    @Test
    fun betaChannelUpdatePolicy() {
        assertTrue(SlotUpdatePolicy.eligible("1.3.0", "1.4.0-beta.1", prerelease = true, allowBeta = true))
        assertFalse(SlotUpdatePolicy.eligible("1.3.0", "1.4.0-beta.1", prerelease = true, allowBeta = false))
        assertTrue(SlotUpdatePolicy.eligible("1.4.0-beta.1", "1.4.0-beta.2", prerelease = true, allowBeta = true))
        assertTrue(SlotUpdatePolicy.eligible("1.4.0-beta.1", "1.4.0", prerelease = false, allowBeta = false))
        assertFalse(SlotUpdatePolicy.eligible("1.4.0-beta.1", "1.3.0", prerelease = false, allowBeta = false))
        assertTrue(SlotUpdatePolicy.eligible("1.4.0", "1.5.0-beta.1", prerelease = true, allowBeta = true))
        assertFalse(SlotUpdatePolicy.eligible("1.4.0", "1.5.0-beta.1", prerelease = true, allowBeta = false))
        assertTrue(SlotUpdatePolicy.eligible("1.4.0-beta.1", "1.5.0-beta.1", prerelease = true, allowBeta = true))
        assertEquals(1, SlotUpdatePolicy.apkRank("ko-1.5.0-beta.1-arm64.apk", "1.5.0-beta.1"))
        assertTrue(SlotUpdatePolicy.eligible("1.5.0-beta.1", "1.5.0-beta.2", prerelease = true, allowBeta = true))
        assertEquals(1, SlotUpdatePolicy.apkRank("ko-1.5.0-beta.2-arm64.apk", "1.5.0-beta.2"))
        assertTrue(SlotUpdatePolicy.eligible("1.5.0-beta.2", "1.5.0-beta.3", prerelease = true, allowBeta = true))
        assertEquals(1, SlotUpdatePolicy.apkRank("ko-1.5.0-beta.3-arm64.apk", "1.5.0-beta.3"))
        assertTrue(SlotUpdatePolicy.eligible("1.5.0-beta.3", "1.5.0-beta.4", prerelease = true, allowBeta = true))
        assertEquals(1, SlotUpdatePolicy.apkRank("ko-1.5.0-beta.4-arm64.apk", "1.5.0-beta.4"))
        assertTrue(SlotUpdatePolicy.eligible("1.5.0-beta.4", "1.5.0-beta.5", prerelease = true, allowBeta = true))
        assertEquals(1, SlotUpdatePolicy.apkRank("ko-1.5.0-beta.5-arm64.apk", "1.5.0-beta.5"))
        assertTrue(SlotUpdatePolicy.eligible("1.5.0-beta.5", "1.5.0-beta.6", prerelease = true, allowBeta = true))
        assertEquals(1, SlotUpdatePolicy.apkRank("ko-1.5.0-beta.6-arm64.apk", "1.5.0-beta.6"))
        assertTrue(SlotUpdatePolicy.eligible("1.5.0-beta.6", "1.5.0-beta.7", prerelease = true, allowBeta = true))
        assertEquals(1, SlotUpdatePolicy.apkRank("ko-1.5.0-beta.7-arm64.apk", "1.5.0-beta.7"))
        assertTrue(SlotUpdatePolicy.eligible("1.5.0-beta.7", "1.5.0-beta.8", prerelease = true, allowBeta = true))
        assertEquals(1, SlotUpdatePolicy.apkRank("ko-1.5.0-beta.8-arm64.apk", "1.5.0-beta.8"))
        assertTrue(SlotUpdatePolicy.eligible("1.5.0-beta.8", "1.5.0-beta.9", prerelease = true, allowBeta = true))
        assertEquals(1, SlotUpdatePolicy.apkRank("ko-1.5.0-beta.9-arm64.apk", "1.5.0-beta.9"))
        assertTrue(SlotUpdatePolicy.eligible("1.5.0-beta.9", "1.5.0-beta.10", prerelease = true, allowBeta = true))
        assertEquals(1, SlotUpdatePolicy.apkRank("ko-1.5.0-beta.10-arm64.apk", "1.5.0-beta.10"))
        assertTrue(SlotUpdatePolicy.eligible("1.4.1", "1.5.0-beta.10", prerelease = true, allowBeta = true))
        assertFalse(SlotUpdatePolicy.eligible("1.4.1", "1.5.0-beta.10", prerelease = true, allowBeta = false))
        assertTrue(SlotUpdatePolicy.canInstallInPlace(23, 24))
        assertFalse(SlotUpdatePolicy.canInstallInPlace(24, 23))
        assertTrue(SlotUpdatePolicy.eligible("1.5.0-beta.10", "1.5.0-beta.11", prerelease = true, allowBeta = true))
        assertEquals(1, SlotUpdatePolicy.apkRank("ko-1.5.0-beta.11-arm64.apk", "1.5.0-beta.11"))
        assertTrue(SlotUpdatePolicy.eligible("1.5.0-beta.11", "1.5.0-beta.12", prerelease = true, allowBeta = true))
        assertEquals(1, SlotUpdatePolicy.apkRank("ko-1.5.0-beta.12-arm64.apk", "1.5.0-beta.12"))
    }

    @Test
    fun pauseScreenSizeTranslatedAndArcadeBiosSynced() {
        for (lang in AppLanguage.entries.filter { it != AppLanguage.SYSTEM }) {
            val label = AppStrings.t("pause_screen_size", lang)
            assertTrue("Missing pause_screen_size for $lang", label.isNotBlank() && label != "pause_screen_size")
            val cheatsLabel = AppStrings.t("pause_cheats", lang)
            assertTrue("Missing pause_cheats for $lang", cheatsLabel.isNotBlank() && cheatsLabel != "pause_cheats")
            val checkCheats = AppStrings.t("set_check_cheats", lang)
            assertTrue("Missing set_check_cheats for $lang", checkCheats.isNotBlank() && checkCheats != "set_check_cheats")
            val refreshCheats = AppStrings.t("pause_refresh_cheats", lang)
            assertTrue("Missing pause_refresh_cheats for $lang", refreshCheats.isNotBlank() && refreshCheats != "pause_refresh_cheats")
            val dimLabel = AppStrings.t("set_screen_dim_timer", lang)
            assertTrue("Missing set_screen_dim_timer for $lang", dimLabel.isNotBlank() && dimLabel != "set_screen_dim_timer")
            val offLabel = AppStrings.t("set_screen_off_timer", lang)
            assertTrue("Missing set_screen_off_timer for $lang", offLabel.isNotBlank() && offLabel != "set_screen_off_timer")
            val shaderLabel = AppStrings.t("pause_shader", lang)
            assertTrue("Missing pause_shader for $lang", shaderLabel.isNotBlank() && shaderLabel != "pause_shader")
            val bezelLabel = AppStrings.t("pause_bezel", lang)
            assertTrue("Missing pause_bezel for $lang", bezelLabel.isNotBlank() && bezelLabel != "pause_bezel")
        }
        assertEquals("OFF", ConsoleStore.formatDimDuration(0))
        assertEquals("30s", ConsoleStore.formatDimDuration(30))
        assertEquals("1m", ConsoleStore.formatDimDuration(60))
        assertEquals("5m", ConsoleStore.formatDimDuration(300))
        assertEquals("OFF", ConsoleStore.formatOffDuration(0))
        assertEquals("10m", ConsoleStore.formatOffDuration(10))
        val sysLang = AppStrings.languageDisplayValue(AppLanguage.SYSTEM, "en-US")
        assertEquals("System (EN)", sysLang)
        assertTrue("Language value should stay concise: $sysLang", sysLang.length <= 14)
        val fakeZip = ByteArray(32).also {
            it[0] = 'P'.code.toByte()
            it[1] = 'K'.code.toByte()
            it[2] = 3.toByte()
            it[3] = 4.toByte()
        }
        for (bios in Systems.ARCADE_BIOS_SETS) {
            assertTrue("BiosLibrary missing valid ZIP handler for $bios.zip", BiosLibrary.valid("$bios.zip", fakeZip))
        }
    }

    @Test
    fun beta6DefaultKeyBindingsAndV2Migration() {
        val defaults = ConsoleKeyEngine.defaultGlobalBindings()
        assertTrue(defaults[ConsoleAction.LETTER_JUMP_PREV].orEmpty().contains("k:${android.view.KeyEvent.KEYCODE_BUTTON_L2}"))
        assertTrue(defaults[ConsoleAction.LETTER_JUMP].orEmpty().contains("k:${android.view.KeyEvent.KEYCODE_BUTTON_R2}"))
        assertTrue(defaults[ConsoleAction.SEARCH].orEmpty().contains("k:${android.view.KeyEvent.KEYCODE_BUTTON_SELECT}"))

        // Default v2 keymap: L2 Search migrates to SELECT Search + L2 Previous Letter
        val engineDefault = ConsoleKeyEngine(null)
        engineDefault.fromJson(
            """{"version":2,"global":{"SEARCH":["k:${android.view.KeyEvent.KEYCODE_BUTTON_L2}","a:${android.view.MotionEvent.AXIS_LTRIGGER}:+"],"LETTER_JUMP":["k:${android.view.KeyEvent.KEYCODE_BUTTON_R2}"]}}"""
        )
        assertTrue(engineDefault.globalTriggers(ConsoleAction.SEARCH).contains("k:${android.view.KeyEvent.KEYCODE_BUTTON_SELECT}"))
        assertFalse(engineDefault.globalTriggers(ConsoleAction.SEARCH).contains("k:${android.view.KeyEvent.KEYCODE_BUTTON_L2}"))
        assertTrue(engineDefault.globalTriggers(ConsoleAction.LETTER_JUMP_PREV).contains("k:${android.view.KeyEvent.KEYCODE_BUTTON_L2}"))

        // Custom non-L2 Search binding in v2 is preserved
        val engineCustom = ConsoleKeyEngine(null)
        engineCustom.fromJson(
            """{"version":2,"global":{"SEARCH":["k:${android.view.KeyEvent.KEYCODE_BUTTON_Y}"]}}"""
        )
        assertEquals(listOf("k:${android.view.KeyEvent.KEYCODE_BUTTON_Y}"), engineCustom.globalTriggers(ConsoleAction.SEARCH))
        assertTrue(engineCustom.globalTriggers(ConsoleAction.LETTER_JUMP_PREV).contains("k:${android.view.KeyEvent.KEYCODE_BUTTON_L2}"))
    }

    @Test
    fun cheatDownloaderMatchingAndValidation() {
        assertTrue(CheatDownloader.isValidFbNeoIni("cheat \"Infinite Credits\"\ndefault 0\n0 \"Disabled\""))
        assertFalse(CheatDownloader.isValidFbNeoIni("404: Not Found"))
        assertFalse(CheatDownloader.isValidFbNeoIni("<html><body>Error</body></html>"))

        assertTrue(CheatDownloader.hasUsableRetroArchCheats("cheat0_desc = \"Ammo\"\ncheat0_code = \"DAHA-AADY\""))
        assertFalse(CheatDownloader.hasUsableRetroArchCheats("cheat0_desc = \"RAM\"\ncheat0_code = \"\"\ncheat0_handler = \"1\""))

        assertEquals("Tom _ Jerry_ Chase", CheatDownloader.fileSafe("Tom & Jerry: Chase"))

        val remote = listOf(
            "Doom (Europe).cht",
            "Doom (Japan).cht",
            "Doom (USA) (Rumbles).cht",
            "Doom (USA) (Action Replay).cht",
            "Doom (World) (diff).cht",
        )
        assertEquals("Doom (USA) (Action Replay).cht", CheatDownloader.matchLibretroFile("Doom (USA)", remote))
        assertEquals("Doom (USA) (Action Replay).cht", CheatDownloader.matchLibretroFile("Doom", remote))
    }

    @Test
    fun saveSlotHasSlotAndStageAfterExit() {
        val dir = kotlin.io.path.createTempDirectory("ko-slot-test").toFile()
        try {
            val digest = "deadbeef1234"
            val core = "mgba"
            assertFalse(SaveSlotManager.hasSlot(dir, digest, core, 1))
            val src = java.io.File(dir, "src.state").apply { writeBytes(byteArrayOf(1, 2, 3, 4, 5)) }
            assertTrue(SaveSlotManager.saveSlot(dir, digest, core, src, 1))
            assertTrue(SaveSlotManager.hasSlot(dir, digest, core, 1))

            // Simulate nativeExitGame() overwriting the active auto-state before staging
            val autoState = java.io.File(dir, "Saves/$digest.$core.state").apply {
                parentFile?.mkdirs()
                writeBytes(byteArrayOf(9, 9, 9))
            }
            assertTrue(SaveSlotManager.stageSlotForLoad(dir, digest, core, 1))
            assertTrue(autoState.readBytes().contentEquals(byteArrayOf(1, 2, 3, 4, 5)))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun allPlatformsHaveFiltersFramesAndGlobalOffControls() {
        assertEquals(18, NativeDisplaySettings.PLATFORMS.size)
        for (p in NativeDisplaySettings.PLATFORMS) {
            val shaders = NativeDisplaySettings.shaderOptions(p)
            val bezels = NativeDisplaySettings.bezelOptions(p)
            assertTrue("Platform $p needs >=2 shader options", shaders.size >= 2)
            assertEquals("Platform $p shader[0] must be off", "off", shaders.first().id)
            assertTrue("Platform $p needs >=2 bezel options", bezels.size >= 2)
            assertEquals("Platform $p bezel[0] must be none", "none", bezels.first().id)
            assertTrue(
                "Platform $p default bezel ${NativeDisplaySettings.defaultBezel(p)} must be valid",
                bezels.any { it.id == NativeDisplaySettings.defaultBezel(p) },
            )
            assertTrue(
                "Platform $p default shader ${NativeDisplaySettings.defaultShader(p)} must be valid",
                shaders.any { it.id == NativeDisplaySettings.defaultShader(p) },
            )
        }
        assertEquals("arcade", NativeDisplaySettings.defaultBezel("arcade"))
        assertEquals("atari2600", NativeDisplaySettings.defaultBezel("atari2600"))
        assertEquals("sega32x", NativeDisplaySettings.defaultBezel("sega32x"))

        val dir = kotlin.io.path.createTempDirectory("ko-display-test").toFile()
        try {
            NativeDisplaySettings.disableAllShaders(dir)
            NativeDisplaySettings.disableAllBezels(dir)
            for (p in NativeDisplaySettings.PLATFORMS) {
                val preset = NativeDisplaySettings.readPlatform(dir, p)
                assertEquals("off", preset.shader)
                assertEquals("none", preset.bezel)
            }

            // Reset restores non-off defaults for Arcade, Atari 2600, and Sega 32X.
            NativeDisplaySettings.resetAllDefaults(dir)
            for (p in listOf("arcade", "atari2600", "sega32x")) {
                val preset = NativeDisplaySettings.readPlatform(dir, p)
                assertEquals("zfastcrt", preset.shader)
                assertEquals(p, preset.bezel)
            }
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun pauseMenuDefaultAndActiveCheatFormatters() {
        assertEquals("zfast-crt (Default)", com.ef50.ko.ui.InGameMenuOverlay.formatOptionWithDefault("zfast-crt", 1, 1))
        assertEquals("Off", com.ef50.ko.ui.InGameMenuOverlay.formatOptionWithDefault("Off", 0, 1))
        assertEquals("Off", com.ef50.ko.ui.InGameMenuOverlay.formatOptionWithDefault("Off", 0, -1))
        assertEquals(null, com.ef50.ko.ui.InGameMenuOverlay.formatActiveCheatsBadge(0))
        assertEquals("1 ON", com.ef50.ko.ui.InGameMenuOverlay.formatActiveCheatsBadge(1))
        assertEquals("3 ON", com.ef50.ko.ui.InGameMenuOverlay.formatActiveCheatsBadge(3))
    }
}
