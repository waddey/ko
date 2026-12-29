package com.ef50.ko

import com.ef50.ko.ui.AppLanguage
import com.ef50.ko.ui.AppStrings
import com.ef50.ko.ui.ConsoleTheme
import com.ef50.ko.ui.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class V140StableFeaturesTest {
    @Test
    fun monoAndTerminalThemesApplyCleanly() {
        ConsoleTheme.applyTheme(ThemeMode.MONO)
        assertEquals(ThemeMode.MONO, ConsoleTheme.currentTheme)
        assertEquals(ConsoleTheme.accent, ConsoleTheme.platformAccent(Systems.NES))
        val monoBg = ConsoleTheme.bg
        val r = (monoBg shr 16) and 0xFF
        val g = (monoBg shr 8) and 0xFF
        val b = monoBg and 0xFF
        assertTrue("Mono bg must be neutral grayscale", r == g && g == b)

        ConsoleTheme.applyTheme(ThemeMode.TERMINAL)
        assertEquals(ThemeMode.TERMINAL, ConsoleTheme.currentTheme)
        assertEquals(ConsoleTheme.accent, ConsoleTheme.platformAccent(Systems.SNES))
        val termAccent = ConsoleTheme.accent
        val tr = (termAccent shr 16) and 0xFF
        val tg = (termAccent shr 8) and 0xFF
        val tb = termAccent and 0xFF
        assertTrue("Terminal accent must be phosphor green", tg > tr && tg > tb)
        assertNotEquals(monoBg, ConsoleTheme.bg)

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
        assertEquals(AppLanguage.EN, AppStrings.resolveLanguage(AppLanguage.SYSTEM, "ar-EG"))
        assertEquals(AppLanguage.EN, AppStrings.resolveLanguage(AppLanguage.SYSTEM, "xx-ZZ"))
        assertEquals(AppLanguage.JA, AppStrings.resolveLanguage(AppLanguage.JA, "en-US"))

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
    fun stableAndBetaOtaUpgradePaths() {
        // v1.4.0 Stable upgrades cleanly from both v1.3.0 AND broken v1.4.0-beta.1
        assertTrue(SlotUpdatePolicy.eligible("1.3.0", "1.4.0", prerelease = false, allowBeta = false))
        assertTrue(SlotUpdatePolicy.eligible("1.4.0-beta.1", "1.4.0", prerelease = false, allowBeta = false))
        assertTrue(SlotUpdatePolicy.eligible("1.4.0-beta.1", "1.4.0", prerelease = false, allowBeta = true))
        // v1.5.0-beta.1 upgrades cleanly on Beta channel only
        assertTrue(SlotUpdatePolicy.eligible("1.4.0", "1.5.0-beta.1", prerelease = true, allowBeta = true))
        assertFalse(SlotUpdatePolicy.eligible("1.4.0", "1.5.0-beta.1", prerelease = true, allowBeta = false))
        assertTrue(SlotUpdatePolicy.eligible("1.4.0-beta.1", "1.5.0-beta.1", prerelease = true, allowBeta = true))
        assertEquals(1, SlotUpdatePolicy.apkRank("ko-1.4.0-arm64.apk", "1.4.0"))
        assertEquals(1, SlotUpdatePolicy.apkRank("ko-1.5.0-beta.1-arm64.apk", "1.5.0-beta.1"))
    }
}
