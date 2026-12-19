package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.example.audio.ArcadeAudio
import com.example.data.SaveRepository
import com.example.game.Direction
import com.example.game.EnemyType
import com.example.game.GamePhase
import com.example.game.GameSettings
import com.example.game.GameSimulation
import com.example.game.HudSnapshot
import com.example.game.PersistentProgress
import com.example.game.RelicId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class AppScreen {
    MAIN_MENU,
    PLAY,
    BESTIARY,
    RELICS,
    SETTINGS
}

class PacSoulsViewModel(application: Application) : AndroidViewModel(application) {
    private val saveRepository = SaveRepository(application.applicationContext)
    private val audio = ArcadeAudio(application.applicationContext)

    private val _screen = MutableStateFlow(AppScreen.MAIN_MENU)
    val screen: StateFlow<AppScreen> = _screen.asStateFlow()

    private val _progress = MutableStateFlow(saveRepository.load())
    val progress: StateFlow<PersistentProgress> = _progress.asStateFlow()

    private val _hud = MutableStateFlow(HudSnapshot())
    val hud: StateFlow<HudSnapshot> = _hud.asStateFlow()

    val simulation: GameSimulation = GameSimulation(
        equippedRelics = _progress.value.equippedRelics(),
        onEnemyDiscovered = ::recordEnemyEncounter,
        onEnemyDefeated = ::recordEnemyDefeat,
        onRunEnded = ::handleRunEnded,
        onStageCleared = ::handleStageCleared
    )

    private var lastHudSyncMs = 0L
    private var lastAutoSaveMs = 0L

    init {
        applyAudioSettings(_progress.value.settings)
        syncHud(force = true)
    }

    // --- Navigation ---

    fun openMainMenu() {
        persistCurrentRunIfActive()
        simulation.pause()
        audio.stopCollectiblesAndPause()
        _screen.value = AppScreen.MAIN_MENU
        syncHud(force = true)
    }

    fun openBestiary() {
        _screen.value = AppScreen.BESTIARY
    }

    fun openRelics() {
        _screen.value = AppScreen.RELICS
    }

    fun openSettings() {
        _screen.value = AppScreen.SETTINGS
    }

    fun startNewRun() {
        simulation.updateRelics(_progress.value.equippedRelics())
        simulation.startNewRun()
        updateProgress { it.copy(savedRun = simulation.toSavedRunSnapshot()) }
        _screen.value = AppScreen.PLAY
        syncHud(force = true)
        updateMusicPlaybackState()
    }

    fun continueRun() {
        simulation.updateRelics(_progress.value.equippedRelics())
        val saved = _progress.value.savedRun
        if (saved != null) {
            simulation.resumeSavedRun(saved)
        } else {
            simulation.startNewRun()
        }
        _screen.value = AppScreen.PLAY
        syncHud(force = true)
        updateMusicPlaybackState()
    }

    fun retryCurrentLevel() {
        simulation.updateRelics(_progress.value.equippedRelics())
        simulation.retryCurrentLevel()
        updateProgress { it.copy(savedRun = simulation.toSavedRunSnapshot()) }
        _screen.value = AppScreen.PLAY
        syncHud(force = true)
        updateMusicPlaybackState()
    }

    fun togglePause() {
        if (simulation.phase == GamePhase.PLAYING) {
            simulation.pause()
            audio.stopCollectiblesAndPause()
            persistCurrentRunIfActive()
        } else if (simulation.phase == GamePhase.PAUSED) {
            simulation.resume()
        }
        syncHud(force = true)
        updateMusicPlaybackState()
    }

    fun pauseIfPlaying() {
        if (_screen.value == AppScreen.PLAY && simulation.phase == GamePhase.PLAYING) {
            simulation.pause()
            audio.stopCollectiblesAndPause()
            persistCurrentRunIfActive()
            syncHud(force = true)
        } else {
            audio.setMusicActive(false)
        }
    }

    fun proceedToNextStage() {
        simulation.advanceFromStageClear()
        persistCurrentRunIfActive()
        syncHud(force = true)
    }

    fun skipStageForDev() {
        simulation.advanceStageForDev()
        updateProgress {
            it.copy(
                bestStage = maxOf(it.bestStage, simulation.stageNumber),
                savedRun = simulation.toSavedRunSnapshot()
            )
        }
        syncHud(force = true)
    }

    // --- Game Loop & Controls ---

    fun stepSimulation(dt: Float, nowMs: Long) {
        simulation.update(dt)
        val events = simulation.drainEvents()
        for (ev in events) {
            audio.onEvent(ev)
        }
        audio.setPowerMode(simulation.player.emberTimer > 0f)
        val phaseChanged = _hud.value.phase != simulation.phase
        if (phaseChanged) {
            updateMusicPlaybackState()
        }
        if (phaseChanged || events.isNotEmpty() || nowMs - lastHudSyncMs >= 50L) {
            syncHud(force = true)
            lastHudSyncMs = nowMs
        }
        if (simulation.phase == GamePhase.PLAYING && nowMs - lastAutoSaveMs >= 3000L) {
            persistCurrentRunIfActive()
            lastAutoSaveMs = nowMs
        }
    }

    fun onDirectionDown(dir: Direction) = simulation.onDirectionPressed(dir)
    fun onDirectionUp(dir: Direction) = simulation.onDirectionReleased(dir)
    fun clearDirections() = simulation.clearHeldDirections()
    fun onDodge() {
        simulation.triggerDodge()
        syncHud(force = true)
    }
    fun onParry() {
        simulation.triggerParry()
        syncHud(force = true)
    }
    fun onEstus() {
        simulation.triggerEstus()
        syncHud(force = true)
    }

    // --- Relics ---

    fun buyRelic(relic: RelicId): Boolean {
        val current = _progress.value
        if (relic.key in current.ownedRelics) return false
        if (current.bankedSouls < relic.cost) return false

        updateProgress {
            val newOwned = it.ownedRelics + relic.key
            // Auto-equip into first empty slot for instant gratification
            val slot1 = if (it.equippedRelicSlot1 == null) relic.key else it.equippedRelicSlot1
            val slot2 = if (it.equippedRelicSlot1 != null && it.equippedRelicSlot2 == null) relic.key else it.equippedRelicSlot2
            it.copy(
                bankedSouls = it.bankedSouls - relic.cost,
                ownedRelics = newOwned,
                equippedRelicSlot1 = slot1,
                equippedRelicSlot2 = slot2
            )
        }
        simulation.updateRelics(_progress.value.equippedRelics())
        return true
    }

    fun equipRelicInSlot(relic: RelicId, slotIndex: Int) {
        val current = _progress.value
        if (relic.key !in current.ownedRelics) return
        updateProgress {
            var s1 = it.equippedRelicSlot1
            var s2 = it.equippedRelicSlot2
            // Avoid duplicating same relic across both slots
            if (slotIndex == 0) {
                if (s2 == relic.key) s2 = s1
                s1 = if (s1 == relic.key) null else relic.key
            } else {
                if (s1 == relic.key) s1 = s2
                s2 = if (s2 == relic.key) null else relic.key
            }
            it.copy(equippedRelicSlot1 = s1, equippedRelicSlot2 = s2)
        }
        simulation.updateRelics(_progress.value.equippedRelics())
    }

    fun unequipSlot(slotIndex: Int) {
        updateProgress {
            if (slotIndex == 0) it.copy(equippedRelicSlot1 = null)
            else it.copy(equippedRelicSlot2 = null)
        }
        simulation.updateRelics(_progress.value.equippedRelics())
    }

    // --- Settings ---

    fun updateSettings(transform: (GameSettings) -> GameSettings) {
        updateProgress {
            val updated = transform(it.settings)
            applyAudioSettings(updated)
            it.copy(settings = updated)
        }
    }

    fun toggleDevModeFromTitleTap(): Boolean {
        var enabledNow = false
        updateSettings {
            enabledNow = !it.devToolsEnabled
            it.copy(devToolsEnabled = enabledNow)
        }
        return enabledNow
    }

    fun resetAllProgress() {
        val fresh = saveRepository.resetAll()
        _progress.value = fresh
        applyAudioSettings(fresh.settings)
        simulation.updateRelics(emptySet())
        simulation.startNewRun()
        syncHud(force = true)
    }

    // --- Persistence Callbacks ---

    private fun recordEnemyEncounter(type: EnemyType) {
        updateProgress {
            val enc = it.enemyEncounters.toMutableMap()
            enc[type.id] = (enc[type.id] ?: 0) + 1
            it.copy(
                discoveredEnemies = it.discoveredEnemies + type.id,
                enemyEncounters = enc
            )
        }
    }

    private fun recordEnemyDefeat(type: EnemyType) {
        updateProgress {
            val def = it.enemyDefeats.toMutableMap()
            def[type.id] = (def[type.id] ?: 0) + 1
            it.copy(
                discoveredEnemies = it.discoveredEnemies + type.id,
                enemyDefeats = def
            )
        }
    }

    private fun handleStageCleared(newBestStage: Int, bankedBonus: Int, bestScore: Int) {
        updateProgress {
            it.copy(
                bankedSouls = it.bankedSouls + bankedBonus,
                bestStage = maxOf(it.bestStage, newBestStage),
                bestScore = maxOf(it.bestScore, bestScore)
            )
        }
    }

    private fun handleRunEnded(bankedDelta: Int, bestStage: Int, bestScore: Int) {
        updateProgress {
            it.copy(
                bankedSouls = it.bankedSouls + bankedDelta,
                bestStage = maxOf(it.bestStage, bestStage),
                bestScore = maxOf(it.bestScore, bestScore),
                savedRun = null
            )
        }
    }

    private fun persistCurrentRunIfActive() {
        val snap = simulation.toSavedRunSnapshot()
        if (snap != null) {
            updateProgress {
                it.copy(
                    bestStage = maxOf(it.bestStage, snap.stageNumber),
                    bestScore = maxOf(it.bestScore, snap.score),
                    savedRun = snap
                )
            }
        }
    }

    private fun updateProgress(transform: (PersistentProgress) -> PersistentProgress) {
        _progress.update { current ->
            val updated = transform(current)
            saveRepository.save(updated)
            updated
        }
    }

    private fun applyAudioSettings(settings: GameSettings) {
        audio.applySettings(settings)
        updateMusicPlaybackState()
    }

    private fun updateMusicPlaybackState() {
        val active = _screen.value == AppScreen.PLAY && simulation.phase == GamePhase.PLAYING
        audio.setMusicActive(active)
    }

    private fun syncHud(force: Boolean = false) {
        if (force) {
            _hud.value = simulation.getHudSnapshot()
        }
    }

    override fun onCleared() {
        super.onCleared()
        audio.release()
    }
}
