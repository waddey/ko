package com.ef50.ko

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.Locale

/**
 * Pure local disk lookup for a game's cached RetroAchievements unlocked/total summary.
 * Never performs network calls and returns null if unconfigured or unindexed.
 */
internal object RaGameSummary {
    data class Summary(
        val unlocked: Int,
        val total: Int,
        val pointsUnlocked: Int,
        val pointsTotal: Int,
    ) {
        val percent: Int get() = if (total <= 0) 0 else (unlocked.coerceIn(0, total) * 100 / total)
        fun formatBadge(): String = if (pointsTotal > 0) {
            "$unlocked / $total Achievements ($percent%) · $pointsUnlocked/$pointsTotal pts"
        } else {
            "$unlocked / $total Achievements ($percent%)"
        }
    }

    fun lookup(filesDir: File, romUri: String): Summary? {
        val username = runCatching { RaAccount.configuredUser(filesDir) }.getOrNull() ?: return null
        return lookupForAccountKey(filesDir, accountKey(username), romUri)
    }

    internal fun lookupForAccountKey(filesDir: File, acctKey: String, romUri: String): Summary? {
        val indexFile = File(filesDir, "ra-smart-rom-index-v1.json")
        if (!indexFile.isFile || indexFile.length() <= 0L) return null
        val md5 = findMd5ForUri(indexFile, romUri) ?: return null
        val accountDir = File(filesDir, "Saves/RetroAchievements/$acctKey")
        val patchFile = File(accountDir, "$md5.json")
        if (!patchFile.isFile || patchFile.length() !in 4L..(8L * 1024 * 1024)) return null

        return runCatching {
            val data = JSONArray(patchFile.readText(Charsets.UTF_8))
            if (data.length() < 1) return@runCatching null
            val patch = data.optJSONObject(0) ?: return@runCatching null
            val achievements = patch.optJSONArray("Achievements") ?: return@runCatching null
            val unlockedIds = HashSet<Long>()

            // Parse unlocks array stored in element 1 if present (IDs or objects with ID/id)
            if (data.length() >= 2) {
                val arr = data.optJSONArray(1)
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val el = arr.opt(i)
                        when (el) {
                            is Number -> unlockedIds.add(el.toLong())
                            is String -> el.toLongOrNull()?.let(unlockedIds::add)
                            is JSONObject -> {
                                val id = el.optLong("ID", el.optLong("id", el.optLong("achievement_id", 0L)))
                                if (id > 0L) unlockedIds.add(id)
                            }
                        }
                    }
                }
            }

            // Also merge locally earned awards from unlocks.json
            val ledgerFile = File(accountDir, "unlocks.json")
            if (ledgerFile.isFile && ledgerFile.length() in 2L..(8L * 1024 * 1024)) {
                runCatching {
                    val ledger = JSONObject(ledgerFile.readText(Charsets.UTF_8))
                    val keys = ledger.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        val entry = ledger.optJSONObject(k)
                        val idFromKey = k.substringAfterLast(':').substringAfterLast('_').toLongOrNull()
                        val idFromObj = entry?.optLong("achievement_id", entry.optLong("id", entry.optLong("ID", 0L))) ?: 0L
                        val finalId = if (idFromObj > 0L) idFromObj else (idFromKey ?: 0L)
                        if (finalId > 0L) unlockedIds.add(finalId)
                    }
                }
            }

            var total = 0
            var unlocked = 0
            var ptsTotal = 0
            var ptsUnlocked = 0
            for (i in 0 until achievements.length()) {
                val a = achievements.optJSONObject(i) ?: continue
                if (a.optInt("Flags", 0) != 3) continue
                val id = a.optLong("ID", 0L)
                val pts = a.optInt("Points", 0).coerceAtLeast(0)
                total++
                ptsTotal += pts
                if (id > 0L && id in unlockedIds) {
                    unlocked++
                    ptsUnlocked += pts
                }
            }
            if (total <= 0) null else Summary(unlocked, total, ptsUnlocked, ptsTotal)
        }.getOrNull()
    }

    private fun findMd5ForUri(indexFile: File, romUri: String): String? = runCatching {
        val obj = JSONObject(indexFile.readText(Charsets.UTF_8))
        val entries = obj.optJSONArray("entries") ?: return@runCatching null
        for (i in 0 until entries.length()) {
            val item = entries.optJSONObject(i) ?: continue
            if (item.optString("uri") == romUri) {
                val md5 = item.optString("md5").lowercase(Locale.ROOT)
                if (md5.length == 32 && md5.all { it in '0'..'9' || it in 'a'..'f' }) return@runCatching md5
            }
        }
        null
    }.getOrNull()

    private fun accountKey(username: String): String {
        val bytes = username.lowercase(Locale.ROOT).toByteArray(Charsets.UTF_8)
        return MessageDigest.getInstance("MD5").digest(bytes)
            .joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }
}
