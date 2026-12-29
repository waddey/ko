package com.ef50.ko

import org.json.JSONObject
import java.io.File

/**
 * Manages 4 manual save-state snapshot slots (Slots 1-4) per game & core on top of
 * the engine's existing auto-resume state, with optional PNG screenshot thumbnails.
 */
internal object SaveSlotManager {
    const val SLOT_COUNT = 4
    private val SAFE_GEN = Regex("[a-zA-Z0-9.-]{1,180}")

    data class SlotInfo(
        val index: Int,
        val exists: Boolean,
        val savedAtMs: Long,
        val sizeBytes: Long,
        val thumbFile: File?,
    )

    fun slotDir(filesDir: File, digest: String, coreLower: String): File =
        File(filesDir, "States/Slots/$digest/$coreLower")

    private fun stateFile(dir: File, slotIndex: Int) = File(dir, "slot$slotIndex.state")
    private fun thumbFile(dir: File, slotIndex: Int) = File(dir, "slot$slotIndex.png")
    private fun metaFile(dir: File, slotIndex: Int) = File(dir, "slot$slotIndex.meta")

    fun activeGenerationStateFile(filesDir: File, digest: String, coreLower: String): File? {
        val index = File(filesDir, "Saves/$digest.$coreLower.state-generation.active")
        if (!index.isFile) return null
        val key = runCatching { index.readText(Charsets.UTF_8).trim() }.getOrNull() ?: return null
        if (!key.startsWith("$digest.$coreLower.gen-") || !SAFE_GEN.matches(key)) return null
        return File(filesDir, "Saves/$key.state")
    }

    fun findActiveAutoState(filesDir: File, target: RetroArchStorage.Target): File? {
        val coreLower = RetroArchStorage.coreLower(target.core)
        val digest = target.romIdentity
        val candidates = buildList<File> {
            activeGenerationStateFile(filesDir, digest, coreLower)?.let(::add)
            add(File(filesDir, "Saves/$digest.$coreLower.state"))
            add(target.stateExportLocal)
            add(target.stateDefaultLocal)
            add(target.stateImportLocal)
        }
        return candidates
            .filter { it.isFile && it.length() > 0L }
            .maxByOrNull { it.lastModified() }
    }

    fun findActiveAutoState(
        filesDir: File,
        digest: String,
        coreLower: String,
        stateExportLocal: File? = null,
        stateDefaultLocal: File? = null,
    ): File? {
        val candidates = buildList<File> {
            activeGenerationStateFile(filesDir, digest, coreLower)?.let(::add)
            add(File(filesDir, "Saves/$digest.$coreLower.state"))
            if (stateExportLocal != null) add(stateExportLocal)
            if (stateDefaultLocal != null) add(stateDefaultLocal)
        }
        return candidates
            .filter { it.isFile && it.length() > 0L }
            .maxByOrNull { it.lastModified() }
    }

    fun listSlots(filesDir: File, digest: String, coreLower: String): List<SlotInfo> {
        val dir = slotDir(filesDir, digest, coreLower)
        return (1..SLOT_COUNT).map { idx ->
            val sf = stateFile(dir, idx)
            if (!sf.isFile || sf.length() <= 0L) {
                SlotInfo(idx, exists = false, savedAtMs = 0L, sizeBytes = 0L, thumbFile = null)
            } else {
                val mf = metaFile(dir, idx)
                val savedAt = runCatching {
                    JSONObject(mf.readText(Charsets.UTF_8)).optLong("savedAt", sf.lastModified())
                }.getOrDefault(sf.lastModified())
                val tf = thumbFile(dir, idx).takeIf { it.isFile && it.length() > 0L }
                SlotInfo(idx, exists = true, savedAtMs = savedAt, sizeBytes = sf.length(), thumbFile = tf)
            }
        }
    }

    fun hasSlot(filesDir: File, digest: String, coreLower: String, slotIndex: Int): Boolean {
        if (slotIndex !in 1..SLOT_COUNT) return false
        val f = stateFile(slotDir(filesDir, digest, coreLower), slotIndex)
        return f.isFile && f.length() > 0L
    }

    fun hasSlot(filesDir: File, target: RetroArchStorage.Target, slotIndex: Int): Boolean =
        hasSlot(filesDir, target.romIdentity, RetroArchStorage.coreLower(target.core), slotIndex)

    fun saveSlot(
        filesDir: File,
        digest: String,
        coreLower: String,
        sourceState: File,
        slotIndex: Int,
        screenshotPng: ByteArray? = null,
        nowMs: Long = System.currentTimeMillis(),
    ): Boolean {
        if (slotIndex !in 1..SLOT_COUNT || !sourceState.isFile || sourceState.length() <= 0L) return false
        return runCatching {
            val dir = slotDir(filesDir, digest, coreLower).apply { mkdirs() }
            val dst = stateFile(dir, slotIndex)
            atomicCopy(sourceState, dst)
            val tf = thumbFile(dir, slotIndex)
            if (screenshotPng != null && screenshotPng.isNotEmpty()) {
                atomicWrite(tf, screenshotPng)
            } else if (tf.isFile) {
                tf.delete()
            }
            val meta = JSONObject().put("savedAt", nowMs).toString()
            atomicWrite(metaFile(dir, slotIndex), meta.toByteArray(Charsets.UTF_8))
            true
        }.getOrDefault(false)
    }

    fun saveSlot(
        filesDir: File,
        target: RetroArchStorage.Target,
        slotIndex: Int,
        screenshotPng: ByteArray? = null,
    ): Boolean {
        val src = findActiveAutoState(filesDir, target) ?: return false
        val coreLower = RetroArchStorage.coreLower(target.core)
        return saveSlot(filesDir, target.romIdentity, coreLower, src, slotIndex, screenshotPng)
    }

    fun stageSlotForLoad(
        filesDir: File,
        digest: String,
        coreLower: String,
        slotIndex: Int,
        extraTargets: List<File> = emptyList(),
    ): Boolean {
        if (slotIndex !in 1..SLOT_COUNT) return false
        val dir = slotDir(filesDir, digest, coreLower)
        val src = stateFile(dir, slotIndex)
        if (!src.isFile || src.length() <= 0L) return false
        return runCatching {
            val savesDir = File(filesDir, "Saves").apply { mkdirs() }
            atomicCopy(src, File(savesDir, "$digest.$coreLower.state"))
            activeGenerationStateFile(filesDir, digest, coreLower)?.let { genFile ->
                atomicCopy(src, genFile)
            }
            for (extra in extraTargets) {
                extra.parentFile?.mkdirs()
                atomicCopy(src, extra)
            }
            true
        }.getOrDefault(false)
    }

    fun stageSlotForLoad(
        filesDir: File,
        target: RetroArchStorage.Target,
        slotIndex: Int,
    ): Boolean {
        val coreLower = RetroArchStorage.coreLower(target.core)
        return stageSlotForLoad(
            filesDir,
            target.romIdentity,
            coreLower,
            slotIndex,
            extraTargets = listOf(target.stateImportLocal, target.stateDefaultLocal),
        )
    }

    fun deleteSlot(filesDir: File, digest: String, coreLower: String, slotIndex: Int): Boolean {
        if (slotIndex !in 1..SLOT_COUNT) return false
        val dir = slotDir(filesDir, digest, coreLower)
        val a = stateFile(dir, slotIndex).delete()
        thumbFile(dir, slotIndex).delete()
        metaFile(dir, slotIndex).delete()
        return a
    }

    private fun atomicCopy(src: File, dst: File) {
        dst.parentFile?.mkdirs()
        val tmp = File(dst.parentFile, dst.name + ".tmp")
        src.inputStream().buffered().use { inp ->
            tmp.outputStream().buffered().use { out ->
                inp.copyTo(out)
            }
        }
        if (!tmp.renameTo(dst)) {
            src.copyTo(dst, overwrite = true)
            tmp.delete()
        }
    }

    private fun atomicWrite(dst: File, bytes: ByteArray) {
        dst.parentFile?.mkdirs()
        val tmp = File(dst.parentFile, dst.name + ".tmp")
        tmp.writeBytes(bytes)
        if (!tmp.renameTo(dst)) {
            dst.writeBytes(bytes)
            tmp.delete()
        }
    }
}
