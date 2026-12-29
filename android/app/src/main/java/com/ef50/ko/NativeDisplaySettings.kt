package com.ef50.ko

import org.json.JSONObject
import java.io.File
import java.util.Locale

/**
 * Reads and updates per-platform Shader, Bezel, and Frame Blending presets directly
 * in the native engine's `slot-konkr-settings.json` (and `slot-konkr-device.json`
 * for device-local bezels when present), preserving all unknown keys cleanly.
 */
internal object NativeDisplaySettings {
    const val SETTINGS_FILE = "slot-konkr-settings.json"
    const val DEVICE_FILE = "slot-konkr-device.json"

    data class Option(val id: String, val label: String)
    data class PlatformPreset(
        val platform: String,
        val shader: String,
        val bezel: String,
        val blending: String,
    )

    val PLATFORMS: List<String> = listOf(
        "gba", "gb", "gbc", "nes", "snes", "md", "sms", "gg",
        "ngp", "ws", "lynx", "pokemini", "pico8", "neogeo", "pce",
        "arcade", "atari2600", "sega32x",
    )

    private val SHADER_HOME = listOf(
        Option("off", "Off"),
        Option("zfastcrt", "zfast-crt"),
        Option("fakelottes", "fakelottes"),
        Option("crtpi", "crt-pi"),
        Option("crteasymode", "crt-easymode"),
        Option("crthyllian", "crt-hyllian"),
        Option("crtaperture", "crt-aperture"),
        Option("crtgdvtrinitron", "GDV Trinitron"),
        Option("crtgeomdeluxe", "CRT Geom Deluxe"),
        Option("crtroyale", "crt-royale"),
        Option("supereagle", "Super Eagle"),
        Option("xbrlv2", "xBR-lv2"),
        Option("sabr", "SABR"),
    )

    private val SHADER_GBA = listOf(
        Option("off", "Off"),
        Option("sharpbilinear", "Sharp Bilinear"),
        Option("lcd1x", "LCD1x"),
        Option("lcd3x", "LCD3x"),
        Option("zfastlcd", "zfast LCD"),
        Option("simpletexgba", "Simpletex"),
        Option("dot", "Dot"),
        Option("lcdgridv2", "LCD Grid V2"),
        Option("lcdgridv2gba", "Grid V2 + GBA"),
        Option("agb001", "AGB-001"),
        Option("ags001", "AGS-001"),
    )

    private val SHADER_GB = listOf(
        Option("off", "Off"),
        Option("sharpbilinear", "Sharp Bilinear"),
        Option("grid", "Grid"),
        Option("lcd1x", "LCD1x"),
        Option("lcd3x", "LCD3x"),
        Option("zfastlcd", "zfast LCD"),
        Option("simpletex", "Simpletex"),
        Option("dot", "Dot"),
        Option("lcdgridv2", "LCD Grid V2"),
        Option("dotmatrix", "Dot Matrix"),
    )

    private val SHADER_GBC = listOf(
        Option("off", "Off"),
        Option("sharpbilinear", "Sharp Bilinear"),
        Option("grid", "Grid"),
        Option("lcd1x", "LCD1x"),
        Option("lcd3x", "LCD3x"),
        Option("zfastlcd", "zfast LCD"),
        Option("simpletex", "Simpletex"),
        Option("dot", "Dot"),
        Option("lcdgridv2", "LCD Grid V2"),
        Option("dotmatrixcolor", "Dot Matrix Color"),
    )

    private val SHADER_LCD = listOf(
        Option("off", "Off"),
        Option("sharpbilinear", "Sharp Bilinear"),
        Option("lcd1x", "LCD1x"),
        Option("lcd3x", "LCD3x"),
        Option("zfastlcd", "zfast LCD"),
        Option("simpletex", "Simpletex"),
        Option("dot", "Dot"),
        Option("lcdgridv2", "LCD Grid V2"),
    )

    private val SHADER_POKEMINI = listOf(
        Option("off", "Off"),
        Option("sharpbilinear", "Sharp Bilinear"),
    )

    private val BLENDING = listOf(
        Option("Off", "Off"),
        Option("Mix", "Mix"),
        Option("Ghosting", "Ghosting"),
    )

    fun shaderOptions(platform: String): List<Option> = when (platform.lowercase(Locale.ROOT)) {
        "gba" -> SHADER_GBA
        "gb" -> SHADER_GB
        "gbc" -> SHADER_GBC
        "gg", "ngp", "ws", "lynx", "pico8" -> SHADER_LCD
        "pokemini" -> SHADER_POKEMINI
        else -> SHADER_HOME
    }

    fun bezelOptions(platform: String): List<Option> = when (platform.lowercase(Locale.ROOT)) {
        "gb" -> listOf(
            Option("none", "Off"),
            Option("default", "Default"),
            Option("gb", "Game Boy"),
            Option("pocket", "Pocket"),
        )
        "gbc" -> listOf(
            Option("none", "Off"),
            Option("default", "Default"),
            Option("color", "Color"),
        )
        "gba" -> listOf(
            Option("none", "Off"),
            Option("gba_classic", "GBA Classic"),
            Option("gba", "GBA"),
            Option("gba_sp", "GBA SP"),
            Option("gba_alt", "GBA Alt"),
        )
        "nes" -> listOf(
            Option("none", "Off"),
            Option("nes", "NES"),
            Option("nes_gray_logo", "NES Silver"),
        )
        "snes" -> listOf(
            Option("none", "Off"),
            Option("snes", "SNES"),
            Option("snes_alt", "SNES Alt"),
            Option("snes_gray_logo", "SNES Silver"),
            Option("snes_gray_logo_alt", "SNES Silver Alt"),
        )
        "md" -> listOf(
            Option("none", "Off"),
            Option("genesis_classic", "Genesis Classic"),
            Option("genesis", "Genesis"),
            Option("mega_drive", "Mega Drive"),
        )
        "sms" -> listOf(
            Option("none", "Off"),
            Option("watomsk_master_system", "Master System"),
            Option("master_system", "Classic Frame"),
        )
        "gg" -> listOf(
            Option("none", "Off"),
            Option("game_gear", "Game Gear"),
        )
        "ngp" -> listOf(
            Option("none", "Off"),
            Option("ngp_auto", "Auto"),
            Option("ngp", "Neo Geo Pocket"),
            Option("ngp_color", "NGP Color"),
        )
        "ws" -> listOf(
            Option("none", "Off"),
            Option("ws_auto", "Auto"),
            Option("ws", "WonderSwan"),
            Option("ws_color", "WonderSwan Color"),
        )
        "lynx" -> listOf(
            Option("none", "Off"),
            Option("lynx", "Lynx"),
            Option("lynx_gold", "Lynx Gold"),
        )
        "pokemini" -> listOf(
            Option("none", "Off"),
            Option("pokemon_mini", "Pokemon Mini"),
        )
        "pico8" -> listOf(
            Option("none", "Off"),
            Option("pico8_pocket", "Pocket"),
            Option("pico8_colour", "Color"),
            Option("pico8_palette", "Palette"),
        )
        "neogeo" -> listOf(
            Option("none", "Off"),
            Option("neo_geo", "Neo Geo"),
        )
        "pce" -> listOf(
            Option("none", "Off"),
            Option("pce_auto", "Auto"),
            Option("pc_engine", "PC Engine"),
            Option("turbo_grafx", "TurboGrafx-16"),
        )
        "arcade" -> listOf(
            Option("none", "Off"),
            Option("arcade", "Arcade"),
            Option("neo_geo", "Neo Geo"),
        )
        "atari2600" -> listOf(
            Option("none", "Off"),
            Option("atari2600", "Atari 2600"),
        )
        "sega32x" -> listOf(
            Option("none", "Off"),
            Option("sega32x", "Sega 32X"),
            Option("genesis_classic", "Genesis Classic"),
            Option("genesis", "Genesis"),
            Option("mega_drive", "Mega Drive"),
        )
        else -> listOf(Option("none", "Off"))
    }

    fun blendingOptions(): List<Option> = BLENDING

    fun defaultShader(platform: String): String = when (platform.lowercase(Locale.ROOT)) {
        "gba", "gb", "gbc" -> "lcd3x"
        "gg", "ngp", "lynx" -> "lcdgridv2"
        "ws" -> "lcd1x"
        "pokemini", "pico8" -> "off"
        else -> "zfastcrt"
    }

    fun defaultBezel(platform: String): String = when (platform.lowercase(Locale.ROOT)) {
        "gb" -> "pocket"
        "gbc" -> "color"
        "gba" -> "gba"
        "nes" -> "nes"
        "snes" -> "snes"
        "md" -> "genesis_classic"
        "sms" -> "watomsk_master_system"
        "gg" -> "game_gear"
        "ngp" -> "ngp_auto"
        "ws" -> "ws_auto"
        "lynx" -> "lynx"
        "pokemini" -> "pokemon_mini"
        "pico8" -> "pico8_pocket"
        "neogeo" -> "neo_geo"
        "pce" -> "pce_auto"
        "arcade" -> "arcade"
        "atari2600" -> "atari2600"
        "sega32x" -> "sega32x"
        else -> "none"
    }

    fun defaultBlending(platform: String): String =
        if (platform.lowercase(Locale.ROOT) == "ws") "Mix" else "Off"

    fun labelFor(options: List<Option>, id: String): String =
        options.firstOrNull { it.id.equals(id, ignoreCase = true) }?.label ?: id

    fun readPlatform(filesDir: File, platform: String): PlatformPreset {
        val key = platform.lowercase(Locale.ROOT)
        val main = readJsonObject(File(filesDir, SETTINGS_FILE))
        val dev = readJsonObject(File(filesDir, DEVICE_FILE))
        val shader = main.optString("shader_$key", "").ifBlank { defaultShader(key) }
        val bezelFromDev = dev.optString("bezel_$key", "")
        val bezel = bezelFromDev.ifBlank { main.optString("bezel_$key", "") }.ifBlank { defaultBezel(key) }
        val blending = main.optString("blending_$key", "").ifBlank { defaultBlending(key) }
        return PlatformPreset(key, shader, bezel, blending)
    }

    fun writeShader(filesDir: File, platform: String, shaderId: String) {
        val key = platform.lowercase(Locale.ROOT)
        updateJsonFile(File(filesDir, SETTINGS_FILE)) { obj ->
            obj.put("shader_$key", shaderId)
        }
    }

    fun writeBezel(filesDir: File, platform: String, bezelId: String) {
        val key = platform.lowercase(Locale.ROOT)
        updateJsonFile(File(filesDir, SETTINGS_FILE)) { obj ->
            obj.put("bezel_$key", bezelId)
        }
        val devFile = File(filesDir, DEVICE_FILE)
        if (devFile.isFile) {
            updateJsonFile(devFile) { obj ->
                obj.put("bezel_$key", bezelId)
            }
        }
    }

    fun writeBlending(filesDir: File, platform: String, blendingId: String) {
        val key = platform.lowercase(Locale.ROOT)
        updateJsonFile(File(filesDir, SETTINGS_FILE)) { obj ->
            obj.put("blending_$key", blendingId)
        }
    }

    fun disableAllShaders(filesDir: File) {
        updateJsonFile(File(filesDir, SETTINGS_FILE)) { obj ->
            for (p in PLATFORMS) obj.put("shader_$p", "off")
        }
    }

    fun disableAllBezels(filesDir: File) {
        updateJsonFile(File(filesDir, SETTINGS_FILE)) { obj ->
            for (p in PLATFORMS) obj.put("bezel_$p", "none")
        }
        val devFile = File(filesDir, DEVICE_FILE)
        if (devFile.isFile) {
            updateJsonFile(devFile) { obj ->
                for (p in PLATFORMS) obj.put("bezel_$p", "none")
            }
        }
    }

    fun resetAllDefaults(filesDir: File) {
        updateJsonFile(File(filesDir, SETTINGS_FILE)) { obj ->
            for (p in PLATFORMS) {
                obj.put("shader_$p", defaultShader(p))
                obj.put("bezel_$p", defaultBezel(p))
                obj.put("blending_$p", defaultBlending(p))
            }
        }
        val devFile = File(filesDir, DEVICE_FILE)
        if (devFile.isFile) {
            updateJsonFile(devFile) { obj ->
                for (p in PLATFORMS) obj.put("bezel_$p", defaultBezel(p))
            }
        }
    }

    private fun readJsonObject(file: File): JSONObject {
        if (!file.isFile) return JSONObject()
        return runCatching { JSONObject(file.readText(Charsets.UTF_8)) }.getOrElse { JSONObject() }
    }

    private fun updateJsonFile(file: File, mutate: (JSONObject) -> Unit) {
        val obj = readJsonObject(file)
        mutate(obj)
        file.parentFile?.mkdirs()
        val text = obj.toString(2)
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(text, Charsets.UTF_8)
        if (!tmp.renameTo(file)) {
            file.writeText(text, Charsets.UTF_8)
            tmp.delete()
        }
    }
}
