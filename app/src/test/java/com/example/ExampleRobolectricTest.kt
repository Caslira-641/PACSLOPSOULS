package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.SaveRepository
import com.example.game.EnemyType
import com.example.game.GameSettings
import com.example.game.PersistentProgress
import com.example.game.RelicId
import com.example.game.SavedRunSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read app name from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("PAC SOULS", appName)
    }

    @Test
    fun `save repository persists full progress across restarts`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = SaveRepository(context)
        repo.resetAll()

        val sample = PersistentProgress(
            bankedSouls = 480,
            ownedRelics = setOf(RelicId.RING_OF_PERSISTENCE.key, RelicId.HEART_OF_ASH.key),
            equippedRelicSlot1 = RelicId.RING_OF_PERSISTENCE.key,
            equippedRelicSlot2 = RelicId.HEART_OF_ASH.key,
            bestStage = 4,
            bestScore = 3200,
            discoveredEnemies = setOf(EnemyType.HUNTER.id, EnemyType.SENTINEL.id),
            enemyEncounters = mapOf(EnemyType.HUNTER.id to 5),
            enemyDefeats = mapOf(EnemyType.SENTINEL.id to 2),
            savedRun = SavedRunSnapshot(
                stageNumber = 3,
                carriedSouls = 140,
                score = 950,
                hp = 3,
                maxHp = 4,
                estus = 2,
                collectedDots = setOf(16, 17, 18)
            ),
            settings = GameSettings(
                soundEnabled = false,
                crtEnabled = true,
                hapticsEnabled = false,
                swapControls = true,
                devToolsEnabled = true,
                masterVolume = 0.65f,
                musicVolume = 0.30f,
                sfxVolume = 0.90f,
                collectibleVolume = 0.55f
            )
        )

        repo.save(sample)
        val reloaded = SaveRepository(context).load()

        assertEquals(480, reloaded.bankedSouls)
        assertEquals(4, reloaded.bestStage)
        assertEquals(3200, reloaded.bestScore)
        assertEquals(sample.ownedRelics, reloaded.ownedRelics)
        assertEquals(RelicId.RING_OF_PERSISTENCE.key, reloaded.equippedRelicSlot1)
        assertEquals(RelicId.HEART_OF_ASH.key, reloaded.equippedRelicSlot2)
        assertTrue(EnemyType.HUNTER.id in reloaded.discoveredEnemies)
        assertEquals(5, reloaded.enemyEncounters[EnemyType.HUNTER.id])
        assertEquals(2, reloaded.enemyDefeats[EnemyType.SENTINEL.id])
        assertEquals(false, reloaded.settings.soundEnabled)
        assertEquals(true, reloaded.settings.swapControls)
        assertEquals(true, reloaded.settings.devToolsEnabled)
        assertEquals(0.65f, reloaded.settings.masterVolume, 0.001f)
        assertEquals(0.30f, reloaded.settings.musicVolume, 0.001f)
        assertEquals(0.90f, reloaded.settings.sfxVolume, 0.001f)
        assertEquals(0.55f, reloaded.settings.collectibleVolume, 0.001f)
        assertNotNull(reloaded.savedRun)
        assertEquals(3, reloaded.savedRun?.stageNumber)
        assertEquals(setOf(16, 17, 18), reloaded.savedRun?.collectedDots)
    }
}
