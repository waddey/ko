package com.ef50.ko.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Optional ultra-light synthesized console UI sounds via SoundPool (OFF by default).
 * Strictly lazy: allocates zero files, zero threads, and zero SoundPool when disabled.
 */
internal object UiSoundEffects {
    private const val SAMPLE_RATE = 48_000
    private var pool: SoundPool? = null
    private var tickId = 0
    private var confirmId = 0
    private var switchId = 0
    private var loaded = false

    fun playTick(context: Context) {
        if (!ConsoleStore.isUiSoundsEnabled(context)) return
        ensureLoaded(context)
        if (tickId != 0) runCatching { pool?.play(tickId, 0.16f, 0.16f, 0, 0, 1.0f) }
    }

    fun playConfirm(context: Context) {
        if (!ConsoleStore.isUiSoundsEnabled(context)) return
        ensureLoaded(context)
        if (confirmId != 0) runCatching { pool?.play(confirmId, 0.22f, 0.22f, 1, 0, 1.0f) }
    }

    fun playSwitch(context: Context) {
        if (!ConsoleStore.isUiSoundsEnabled(context)) return
        ensureLoaded(context)
        if (switchId != 0) runCatching { pool?.play(switchId, 0.18f, 0.18f, 0, 0, 1.0f) }
    }

    @Synchronized
    fun release() {
        runCatching { pool?.release() }
        pool = null
        tickId = 0
        confirmId = 0
        switchId = 0
        loaded = false
    }

    @Synchronized
    private fun ensureLoaded(context: Context) {
        if (loaded && pool != null) return
        runCatching {
            val dir = File(context.cacheDir, "ko_ui_sfx").apply { mkdirs() }
            val tickFile = File(dir, "ui_tick.wav")
            val confirmFile = File(dir, "ui_confirm.wav")
            val switchFile = File(dir, "ui_switch.wav")
            if (!tickFile.isFile) tickFile.writeBytes(buildToneWav(durationMs = 16, startHz = 920.0, endHz = 620.0, decay = 9.0))
            if (!confirmFile.isFile) confirmFile.writeBytes(buildTwoToneWav(durationMs = 34, hz1 = 660.0, hz2 = 990.0))
            if (!switchFile.isFile) switchFile.writeBytes(buildToneWav(durationMs = 22, startHz = 420.0, endHz = 680.0, decay = 7.0))

            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val sp = SoundPool.Builder()
                .setMaxStreams(2)
                .setAudioAttributes(attrs)
                .build()
            tickId = sp.load(tickFile.absolutePath, 1)
            confirmId = sp.load(confirmFile.absolutePath, 1)
            switchId = sp.load(switchFile.absolutePath, 1)
            pool = sp
            loaded = true
        }
    }

    private fun buildToneWav(durationMs: Int, startHz: Double, endHz: Double, decay: Double): ByteArray {
        val count = (SAMPLE_RATE * durationMs) / 1000
        val pcm = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / count
            val freq = startHz + (endHz - startHz) * t
            phase += 2.0 * PI * freq / SAMPLE_RATE
            val env = exp(-decay * t) * (1.0 - exp(-90.0 * t))
            pcm[i] = (sin(phase) * env * 14_000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return encodeMonoWav16(pcm)
    }

    private fun buildTwoToneWav(durationMs: Int, hz1: Double, hz2: Double): ByteArray {
        val count = (SAMPLE_RATE * durationMs) / 1000
        val half = count / 2
        val pcm = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / count
            val freq = if (i < half) hz1 else hz2
            phase += 2.0 * PI * freq / SAMPLE_RATE
            val env = exp(-4.8 * t) * (1.0 - exp(-120.0 * t))
            pcm[i] = (sin(phase) * env * 13_500.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return encodeMonoWav16(pcm)
    }

    private fun encodeMonoWav16(pcm: ShortArray): ByteArray {
        val dataBytes = pcm.size * 2
        val out = ByteArrayOutputStream(44 + dataBytes)
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray(Charsets.US_ASCII))
        header.putInt(36 + dataBytes)
        header.put("WAVE".toByteArray(Charsets.US_ASCII))
        header.put("fmt ".toByteArray(Charsets.US_ASCII))
        header.putInt(16)
        header.putShort(1) // PCM
        header.putShort(1) // Mono
        header.putInt(SAMPLE_RATE)
        header.putInt(SAMPLE_RATE * 2)
        header.putShort(2) // Block align
        header.putShort(16) // Bits per sample
        header.put("data".toByteArray(Charsets.US_ASCII))
        header.putInt(dataBytes)
        out.write(header.array())
        val data = ByteBuffer.allocate(dataBytes).order(ByteOrder.LITTLE_ENDIAN)
        for (s in pcm) data.putShort(s)
        out.write(data.array())
        return out.toByteArray()
    }
}
