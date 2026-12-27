package com.ef50.ko

import com.ef50.ko.ui.ConsoleStore
import com.ef50.ko.ui.TitleCleaner
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class V130FeaturesTest {
    @Test
    fun titleCleanerStripsDumpTagsAndPreservesCoreTitle() {
        assertEquals(
            "Super Mario World",
            TitleCleaner.clean("Super Mario World (USA) (Rev 1) [!]"),
        )
        assertEquals(
            "The Legend of Zelda: A Link to the Past",
            TitleCleaner.clean("The Legend of Zelda: A Link to the Past (USA, Europe) (En,Fr,De)"),
        )
        assertEquals(
            "Pokemon - Emerald Version",
            TitleCleaner.clean("Pokemon - Emerald Version (USA, Europe) (v1.1) [b1]"),
        )
        assertEquals(
            "Metroid Zero Mission",
            TitleCleaner.clean("Metroid Zero Mission (Beta) (Proto) [T+Eng]"),
        )
        assertEquals(
            "Tetris (DX)",
            TitleCleaner.clean("Tetris (DX) (World) (SGB Enhanced)"),
        )
        assertEquals("(USA)", TitleCleaner.clean("(USA)"))
    }

    @Test
    fun nativeDisplaySettingsRoundTripsAndPreservesUnknownKeys() {
        val dir = Files.createTempDirectory("ko-native-disp").toFile()
        try {
            val main = File(dir, NativeDisplaySettings.SETTINGS_FILE)
            main.writeText(JSONObject().put("custom_flag", 42).put("shader_snes", "zfastcrt").toString(), Charsets.UTF_8)
            val dev = File(dir, NativeDisplaySettings.DEVICE_FILE)
            dev.writeText(JSONObject().put("touchscreen", true).put("bezel_snes", "snes").toString(), Charsets.UTF_8)

            val before = NativeDisplaySettings.readPlatform(dir, "snes")
            assertEquals("zfastcrt", before.shader)
            assertEquals("snes", before.bezel)
            assertEquals("Off", before.blending)

            NativeDisplaySettings.writeShader(dir, "snes", "crtroyale")
            NativeDisplaySettings.writeBezel(dir, "snes", "none")
            NativeDisplaySettings.writeBlending(dir, "snes", "Mix")

            val after = NativeDisplaySettings.readPlatform(dir, "snes")
            assertEquals("crtroyale", after.shader)
            assertEquals("none", after.bezel)
            assertEquals("Mix", after.blending)

            val mainObj = JSONObject(main.readText(Charsets.UTF_8))
            assertEquals(42, mainObj.getInt("custom_flag"))
            val devObj = JSONObject(dev.readText(Charsets.UTF_8))
            assertTrue(devObj.getBoolean("touchscreen"))
            assertEquals("none", devObj.getString("bezel_snes"))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun saveSlotManagerSavesListsStagesAndDeletes() {
        val dir = Files.createTempDirectory("ko-slots").toFile()
        try {
            val digest = "0123456789abcdef0123456789abcdef"
            val core = "mgba"
            val saves = File(dir, "Saves").apply { mkdirs() }
            val activeState = File(saves, "$digest.$core.state").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }
            val genActive = File(saves, "$digest.$core.state-generation.active").apply {
                writeText("$digest.$core.gen-0001")
            }
            val genFile = File(saves, "$digest.$core.gen-0001.state").apply { writeBytes(byteArrayOf(9, 9, 9)) }
            assertTrue(genActive.isFile && genFile.isFile)

            val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47)
            assertTrue(SaveSlotManager.saveSlot(dir, digest, core, activeState, 2, png, nowMs = 123456L))

            val slots = SaveSlotManager.listSlots(dir, digest, core)
            assertEquals(4, slots.size)
            assertFalse(slots[0].exists)
            assertTrue(slots[1].exists)
            assertEquals(123456L, slots[1].savedAtMs)
            assertEquals(4L, slots[1].sizeBytes)
            assertNotNull(slots[1].thumbFile)

            val extra = File(dir, "States/mGBA/Game.state.auto")
            activeState.writeBytes(byteArrayOf(7, 7, 7))
            assertTrue(SaveSlotManager.stageSlotForLoad(dir, digest, core, 2, extraTargets = listOf(extra)))
            assertEquals(listOf<Byte>(1, 2, 3, 4), activeState.readBytes().toList())
            assertEquals(listOf<Byte>(1, 2, 3, 4), genFile.readBytes().toList())
            assertEquals(listOf<Byte>(1, 2, 3, 4), extra.readBytes().toList())

            assertTrue(SaveSlotManager.deleteSlot(dir, digest, core, 2))
            assertFalse(SaveSlotManager.listSlots(dir, digest, core)[1].exists)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun raGameSummaryReadsCachedPatchAndUnlocks() {
        val dir = Files.createTempDirectory("ko-ra-sum").toFile()
        try {
            val uri = "content://roms/zelda.gba"
            val md5 = "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"
            val acctKey = "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb"
            File(dir, "ra-smart-rom-index-v1.json").writeText(
                JSONObject().put("schema", 1).put("entries", JSONArray().put(
                    JSONObject().put("uri", uri).put("md5", md5),
                )).toString(),
                Charsets.UTF_8,
            )
            val acctDir = File(dir, "Saves/RetroAchievements/$acctKey").apply { mkdirs() }
            val patch = JSONObject().put("Achievements", JSONArray().apply {
                put(JSONObject().put("ID", 101).put("Flags", 3).put("Points", 10))
                put(JSONObject().put("ID", 102).put("Flags", 3).put("Points", 25))
                put(JSONObject().put("ID", 103).put("Flags", 5).put("Points", 50)) // unofficial ignored
            })
            val unlocks = JSONArray().put(101)
            File(acctDir, "$md5.json").writeText(JSONArray().put(patch).put(unlocks).toString(), Charsets.UTF_8)

            val sum = RaGameSummary.lookupForAccountKey(dir, acctKey, uri)
            assertNotNull(sum)
            assertEquals(1, sum!!.unlocked)
            assertEquals(2, sum.total)
            assertEquals(10, sum.pointsUnlocked)
            assertEquals(35, sum.pointsTotal)
            assertEquals(50, sum.percent)
            assertNull(RaGameSummary.lookupForAccountKey(dir, acctKey, "content://roms/missing.gba"))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun storePlatformOrderAndSearchHistoryPersistCleanly() {
        val dir = Files.createTempDirectory("ko-store-v130").toFile()
        try {
            ConsoleStore.savePlatformOrderFile(dir, listOf("SNES", "gba", "nes", "gba"))
            assertEquals(listOf("snes", "gba", "nes"), ConsoleStore.loadPlatformOrderFile(dir))

            val h1 = ConsoleStore.mergeSearchHistory(emptyList(), "mario")
            val h2 = ConsoleStore.mergeSearchHistory(h1, "zelda")
            val h3 = ConsoleStore.mergeSearchHistory(h2, "MARIO")
            val h4 = ConsoleStore.mergeSearchHistory(h3, "a") // too short, ignored
            assertEquals(listOf("MARIO", "zelda"), h4)
            assertEquals(listOf("MARIO", "zelda"), ConsoleStore.parseSearchHistory(JSONArray(h4).toString()))
        } finally {
            dir.deleteRecursively()
        }
    }
}
