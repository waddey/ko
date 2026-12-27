package com.ef50.ko

import com.ef50.ko.input.ConsoleAction
import com.ef50.ko.input.ConsoleKeyEngine
import com.ef50.ko.input.KeyTrigger
import com.ef50.ko.input.RetroButton
import com.ef50.ko.ui.ConsoleStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File

class PersistenceAndRecentsTest {
    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun recentsRecordCheckAndRemove() {
        val dir = tmp.newFolder("files")
        ConsoleStore.recordRecent(dir, "game://a")
        ConsoleStore.recordRecent(dir, "game://b")
        assertTrue(ConsoleStore.isRecent(ConsoleStore.loadRecents(dir), "game://a"))
        assertTrue(ConsoleStore.isRecent(ConsoleStore.loadRecents(dir), "game://b"))

        assertTrue(ConsoleStore.removeRecent(dir, "game://a"))
        val after = ConsoleStore.loadRecents(dir)
        assertFalse(ConsoleStore.isRecent(after, "game://a"))
        assertTrue(ConsoleStore.isRecent(after, "game://b"))
        assertFalse(ConsoleStore.removeRecent(dir, "game://a"))
    }

    @Test
    fun keyEngineSaveAndReloadRetainsBindings() {
        val dir = tmp.newFolder("keys")
        val engine = ConsoleKeyEngine(dir)
        engine.setGlobalPrimary(ConsoleAction.SEARCH, KeyTrigger.Key(42))
        engine.setPlatformBinding("gba", RetroButton.A, KeyTrigger.Key(99))

        val reloaded = ConsoleKeyEngine(dir)
        assertEquals("k:42", reloaded.globalTriggers(ConsoleAction.SEARCH).firstOrNull())
        assertEquals(RetroButton.A.androidCode, reloaded.platformBindings["gba"]?.get("k:99"))

        // Verify explicit reload() also restores persisted values after in-memory changes.
        reloaded.setGlobalPrimary(ConsoleAction.SEARCH, KeyTrigger.Key(7))
        // Note: setGlobalPrimary saves immediately; overwrite file from original snapshot instead.
        File(dir, ConsoleKeyEngine.KEYMAP_FILE).writeText(engine.toJson(), Charsets.UTF_8)
        reloaded.reload()
        assertEquals("k:42", reloaded.globalTriggers(ConsoleAction.SEARCH).firstOrNull())
    }

    @Test
    fun backupZipIncludesKeymapAndHiddenSystems() {
        val src = tmp.newFolder("src")
        val dst = tmp.newFolder("dst")
        File(src, ConsoleKeyEngine.KEYMAP_FILE).writeText("""{"version":2}""", Charsets.UTF_8)
        File(src, "konkr-hidden-systems.json").writeText("""["lynx","ws"]""", Charsets.UTF_8)
        File(src, "konkr-recents.json").writeText("""["game://test"]""", Charsets.UTF_8)

        val buf = ByteArrayOutputStream()
        val exp = BackupZipManager.exportFiles(src, """{"theme_mode":"RETRO"}""", buf)
        assertTrue(exp.files >= 4)

        var prefsOut: String? = null
        val imp = BackupZipManager.importFiles(dst, ByteArrayInputStream(buf.toByteArray())) {
            prefsOut = it
        }
        assertTrue(imp.files >= 4)
        assertTrue(File(dst, ConsoleKeyEngine.KEYMAP_FILE).isFile)
        assertTrue(File(dst, "konkr-hidden-systems.json").isFile)
        assertTrue(File(dst, "konkr-recents.json").isFile)
        assertEquals("""{"theme_mode":"RETRO"}""", prefsOut)
    }
}
