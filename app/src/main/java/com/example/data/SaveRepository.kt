package com.example.data

import android.content.Context
import android.content.SharedPreferences
import com.example.game.EnemyType
import com.example.game.GameSettings
import com.example.game.PersistentProgress
import com.example.game.RelicId
import com.example.game.SavedRunSnapshot
import org.json.JSONArray
import org.json.JSONObject

class SaveRepository(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): PersistentProgress {
        val raw = prefs.getString(KEY_SAVE_JSON, null) ?: return PersistentProgress()
        return try {
            decode(raw)
        } catch (_: Exception) {
            PersistentProgress()
        }
    }

    fun save(progress: PersistentProgress) {
        prefs.edit().putString(KEY_SAVE_JSON, encode(progress)).apply()
    }

    fun resetAll(): PersistentProgress {
        prefs.edit().clear().apply()
        return PersistentProgress()
    }

    fun encode(progress: PersistentProgress): String {
        val root = JSONObject()
        root.put("bankedSouls", progress.bankedSouls)
        root.put("bestStage", progress.bestStage)
        root.put("bestScore", progress.bestScore)
        root.put("equippedRelicSlot1", progress.equippedRelicSlot1 ?: JSONObject.NULL)
        root.put("equippedRelicSlot2", progress.equippedRelicSlot2 ?: JSONObject.NULL)

        val ownedArr = JSONArray()
        progress.ownedRelics.forEach { ownedArr.put(it) }
        root.put("ownedRelics", ownedArr)

        val discArr = JSONArray()
        progress.discoveredEnemies.forEach { discArr.put(it) }
        root.put("discoveredEnemies", discArr)

        val encObj = JSONObject()
        progress.enemyEncounters.forEach { (k, v) -> encObj.put(k, v) }
        root.put("enemyEncounters", encObj)

        val defObj = JSONObject()
        progress.enemyDefeats.forEach { (k, v) -> defObj.put(k, v) }
        root.put("enemyDefeats", defObj)

        val s = progress.settings
        root.put(
            "settings",
            JSONObject()
                .put("soundEnabled", s.soundEnabled)
                .put("crtEnabled", s.crtEnabled)
                .put("hapticsEnabled", s.hapticsEnabled)
                .put("swapControls", s.swapControls)
                .put("devToolsEnabled", s.devToolsEnabled)
                .put("masterVolume", s.masterVolume.toDouble())
                .put("musicVolume", s.musicVolume.toDouble())
                .put("sfxVolume", s.sfxVolume.toDouble())
                .put("collectibleVolume", s.collectibleVolume.toDouble())
        )

        progress.savedRun?.let { run ->
            val dotsArr = JSONArray()
            run.collectedDots.forEach { dotsArr.put(it) }
            root.put(
                "savedRun",
                JSONObject()
                    .put("stageNumber", run.stageNumber)
                    .put("carriedSouls", run.carriedSouls)
                    .put("score", run.score)
                    .put("hp", run.hp)
                    .put("maxHp", run.maxHp)
                    .put("estus", run.estus)
                    .put("collectedDots", dotsArr)
            )
        } ?: root.put("savedRun", JSONObject.NULL)

        return root.toString()
    }

    fun decode(raw: String): PersistentProgress {
        val root = JSONObject(raw)
        val owned = mutableSetOf<String>()
        root.optJSONArray("ownedRelics")?.let { arr ->
            for (i in 0 until arr.length()) {
                val key = arr.optString(i)
                if (RelicId.fromKey(key) != null) owned.add(key)
            }
        }

        val discovered = mutableSetOf<String>()
        root.optJSONArray("discoveredEnemies")?.let { arr ->
            for (i in 0 until arr.length()) {
                val id = arr.optString(i)
                if (EnemyType.entries.any { it.id == id }) discovered.add(id)
            }
        }

        val encounters = mutableMapOf<String, Int>()
        root.optJSONObject("enemyEncounters")?.let { obj ->
            obj.keys().forEach { k -> encounters[k] = obj.optInt(k, 0) }
        }

        val defeats = mutableMapOf<String, Int>()
        root.optJSONObject("enemyDefeats")?.let { obj ->
            obj.keys().forEach { k -> defeats[k] = obj.optInt(k, 0) }
        }

        val settingsObj = root.optJSONObject("settings")
        val settings = if (settingsObj != null) {
            GameSettings(
                soundEnabled = settingsObj.optBoolean("soundEnabled", true),
                crtEnabled = settingsObj.optBoolean("crtEnabled", true),
                hapticsEnabled = settingsObj.optBoolean("hapticsEnabled", true),
                swapControls = settingsObj.optBoolean("swapControls", false),
                devToolsEnabled = settingsObj.optBoolean("devToolsEnabled", false),
                masterVolume = settingsObj.optDouble("masterVolume", 0.85).toFloat().coerceIn(0f, 1f),
                musicVolume = settingsObj.optDouble("musicVolume", 0.50).toFloat().coerceIn(0f, 1f),
                sfxVolume = settingsObj.optDouble("sfxVolume", 0.85).toFloat().coerceIn(0f, 1f),
                collectibleVolume = settingsObj.optDouble("collectibleVolume", 0.75).toFloat().coerceIn(0f, 1f)
            )
        } else {
            GameSettings()
        }

        val runObj = root.optJSONObject("savedRun")
        val savedRun = if (runObj != null) {
            val dots = mutableSetOf<Int>()
            runObj.optJSONArray("collectedDots")?.let { arr ->
                for (i in 0 until arr.length()) dots.add(arr.optInt(i))
            }
            SavedRunSnapshot(
                stageNumber = runObj.optInt("stageNumber", 1).coerceAtLeast(1),
                carriedSouls = runObj.optInt("carriedSouls", 0).coerceAtLeast(0),
                score = runObj.optInt("score", 0).coerceAtLeast(0),
                hp = runObj.optInt("hp", 3).coerceIn(1, 5),
                maxHp = runObj.optInt("maxHp", 3).coerceIn(3, 5),
                estus = runObj.optInt("estus", 3).coerceIn(0, 3),
                collectedDots = dots
            )
        } else null

        val slot1 = root.optString("equippedRelicSlot1", "").ifBlank { null }
            ?.takeIf { RelicId.fromKey(it) != null && it != "null" }
        val slot2 = root.optString("equippedRelicSlot2", "").ifBlank { null }
            ?.takeIf { RelicId.fromKey(it) != null && it != "null" }

        return PersistentProgress(
            bankedSouls = root.optInt("bankedSouls", 0).coerceAtLeast(0),
            ownedRelics = owned,
            equippedRelicSlot1 = slot1,
            equippedRelicSlot2 = slot2,
            bestStage = root.optInt("bestStage", 1).coerceAtLeast(1),
            bestScore = root.optInt("bestScore", 0).coerceAtLeast(0),
            discoveredEnemies = discovered,
            enemyEncounters = encounters,
            enemyDefeats = defeats,
            savedRun = savedRun,
            settings = settings
        )
    }

    companion object {
        private const val PREFS_NAME = "pac_souls_save_prefs"
        private const val KEY_SAVE_JSON = "progress_json_v1"
    }
}
