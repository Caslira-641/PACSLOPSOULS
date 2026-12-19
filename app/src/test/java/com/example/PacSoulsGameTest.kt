package com.example

import com.example.game.ArcadeCamera
import com.example.game.Direction
import com.example.game.EnemyAiPhase
import com.example.game.EnemyType
import com.example.game.GamePhase
import com.example.game.GameSimulation
import com.example.game.JoystickInput
import com.example.game.JoystickOctant
import com.example.game.MazeDefinitions
import com.example.game.ParsedMaze
import com.example.game.RelicId
import com.example.game.TileType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class PacSoulsGameTest {

    @Test
    fun allSixMazesHaveExactDimensionsAndDistinctWallLayouts() {
        assertEquals(6, MazeDefinitions.layouts.size)
        val errors = mutableListOf<String>()
        val signatures = mutableSetOf<String>()

        for (layout in MazeDefinitions.layouts) {
            if (layout.height != MazeDefinitions.GRID_HEIGHT) {
                errors.add("Height mismatch in ${layout.name}: ${layout.height} != ${MazeDefinitions.GRID_HEIGHT}")
            }
            for ((rowIdx, row) in layout.rows.withIndex()) {
                if (row.length != MazeDefinitions.GRID_WIDTH) {
                    errors.add("Width mismatch in ${layout.name} row $rowIdx (len=${row.length}): '$row'")
                }
            }
            if (layout.sections.size != 3) {
                errors.add("${layout.name} must define exactly 3 sections (got ${layout.sections.size})")
            }
            val sig = layout.wallSignature()
            if (!signatures.add(sig)) {
                errors.add("Duplicate wall layout detected for ${layout.name}")
            }
        }

        assertTrue("Maze dimension/layout errors:\n${errors.joinToString("\n")}", errors.isEmpty())
        assertEquals(6, signatures.size)
    }

    @Test
    fun allCollectiblesPowerPelletsSectionsAndEnemiesAreValidAndReachable() {
        val errors = mutableListOf<String>()

        for (stage in 1..6) {
            val maze = MazeDefinitions.parseStage(stage)
            val reachable = MazeDefinitions.reachableTiles(maze)
            val name = maze.layout.name

            if (!maze.isWalkable(maze.playerSpawn.x, maze.playerSpawn.y)) {
                errors.add("$name: player spawn (${maze.playerSpawn.x},${maze.playerSpawn.y}) is not walkable")
            }

            // Exactly 2 Power Pellets per level, in distinct sections, not adjacent to spawn
            if (maze.initialEmbers.size != MazeDefinitions.POWER_PELLETS_PER_LEVEL) {
                errors.add("$name: expected 2 power pellets, found ${maze.initialEmbers.size}")
            }
            val pelletSections = mutableSetOf<Int>()
            for (ember in maze.initialEmbers) {
                val x = maze.decodeX(ember)
                val y = maze.decodeY(ember)
                if (maze.tiles[y][x] == TileType.WALL) {
                    errors.add("$name: power pellet inside wall at ($x,$y)")
                }
                if (ember !in reachable) {
                    errors.add("$name: unreachable power pellet at ($x,$y)")
                }
                val distFromSpawn = abs(x - maze.playerSpawn.x) + abs(y - maze.playerSpawn.y)
                if (distFromSpawn < 6) {
                    errors.add("$name: power pellet at ($x,$y) too close to spawn ($distFromSpawn)")
                }
                pelletSections.add(maze.sectionIndexAt(y))
            }
            if (maze.initialEmbers.size == 2 && pelletSections.size < 2) {
                errors.add("$name: both power pellets are in the same section ($pelletSections)")
            }

            // All dots reachable and not in walls
            for (dot in maze.initialDots) {
                val x = maze.decodeX(dot)
                val y = maze.decodeY(dot)
                if (maze.tiles[y][x] == TileType.WALL) {
                    errors.add("$name: dot inside wall at ($x,$y)")
                }
                if (dot !in reachable) {
                    errors.add("$name: unreachable dot at ($x,$y)")
                }
            }

            // All 3 sections physically reachable from player spawn via tunnel rows 10 and 20
            val visitedSections = reachable.map { maze.sectionIndexAt(maze.decodeY(it)) }.toSet()
            if (visitedSections != setOf(0, 1, 2)) {
                errors.add("$name: not all 3 sections reachable from spawn (visited=$visitedSections)")
            }
            val isolated = reachableWithoutCrossings(maze, setOf(10, 20))
            val isolatedSections = isolated.map { maze.sectionIndexAt(maze.decodeY(it)) }.toSet()
            if (isolatedSections.size != 1) {
                errors.add("$name: sealing connector rows 10 and 20 did not separate sections (still got $isolatedSections)")
            }

            // Enemy spawns valid, reachable, and safe distance from spawn
            for ((type, pos) in maze.enemySpawns) {
                val code = maze.encode(pos.x, pos.y)
                if (maze.tiles[pos.y][pos.x] == TileType.WALL) {
                    errors.add("$name: enemy $type inside wall at (${pos.x},${pos.y})")
                }
                if (code !in reachable) {
                    errors.add("$name: unreachable enemy $type at (${pos.x},${pos.y})")
                }
                val dist = abs(pos.x - maze.playerSpawn.x) + abs(pos.y - maze.playerSpawn.y)
                if (dist < 3) {
                    errors.add("$name: enemy $type spawns too close to player (dist=$dist)")
                }
            }
        }

        assertTrue("Maze validation errors:\n${errors.joinToString("\n")}", errors.isEmpty())
    }

    private fun reachableWithoutCrossings(maze: ParsedMaze, blockedRows: Set<Int>): Set<Int> {
        val visited = mutableSetOf<Int>()
        val queue = ArrayDeque<Pair<Int, Int>>()
        val start = maze.playerSpawn.x to maze.playerSpawn.y
        if (!maze.isWalkable(start.first, start.second)) return visited
        visited.add(maze.encode(start.first, start.second))
        queue.add(start)

        while (queue.isNotEmpty()) {
            val (x, y) = queue.removeFirst()
            for (d in Direction.entries) {
                val nxRaw = x + d.dx
                val ny = y + d.dy
                if (ny in blockedRows) continue
                if (!maze.isWalkable(nxRaw, ny)) continue
                val nx = maze.wrapX(nxRaw, ny)
                val code = maze.encode(nx, ny)
                if (visited.add(code)) queue.add(nx to ny)
            }
        }
        return visited
    }

    @Test
    fun stageProgressionLoadsAllSixDistinctMazesAndCyclesAtStageSeven() {
        val sim = GameSimulation()
        val seenNames = mutableListOf<String>()
        val seenWallSigs = mutableSetOf<String>()

        for (expectedStage in 1..6) {
            assertEquals(expectedStage, sim.stageNumber)
            seenNames.add(sim.maze.layout.name)
            seenWallSigs.add(sim.maze.layout.wallSignature())
            sim.advanceStageForDev()
        }

        assertEquals(
            listOf("Forgotten Crypt", "Labyrinth", "Catacombs", "Fortress", "Spiral", "Abyss"),
            seenNames
        )
        assertEquals(6, seenWallSigs.size)

        // Stage 7 cycles cleanly back to Forgotten Crypt with increased cycle number
        assertEquals(7, sim.stageNumber)
        assertEquals("Forgotten Crypt", sim.maze.layout.name)
        assertEquals(2, sim.getHudSnapshot().cycleNumber)
    }

    @Test
    fun playerMovesInFourDirectionsAndCannotCrossWalls() {
        val sim = GameSimulation()
        val startX = sim.player.x

        sim.onDirectionPressed(Direction.RIGHT)
        repeat(15) { sim.update(0.016f) }
        assertTrue("Player should move right", sim.player.x > startX)
        assertNotEquals(TileType.WALL, sim.maze.tiles[sim.player.tileY][sim.player.tileX])

        sim.onDirectionReleased(Direction.RIGHT)
        sim.onDirectionPressed(Direction.LEFT)
        repeat(35) { sim.update(0.016f) }
        assertTrue("Player should move left", sim.player.x < startX)

        sim.onDirectionPressed(Direction.UP)
        repeat(40) { sim.update(0.016f) }
        assertNotEquals(
            "Player entered a wall tile!",
            TileType.WALL,
            sim.maze.tiles[sim.player.tileY][sim.player.tileX]
        )

        sim.onDirectionPressed(Direction.DOWN)
        repeat(40) { sim.update(0.016f) }
        assertNotEquals(
            "Player entered a wall tile going down!",
            TileType.WALL,
            sim.maze.tiles[sim.player.tileY][sim.player.tileX]
        )
    }

    @Test
    fun collectingDotsIncreasesSoulsAndCompletesStage() {
        val sim = GameSimulation()
        val initialDots = sim.activeDots.size
        assertTrue(initialDots > 60)
        assertEquals(2, sim.activeEmbers.size)

        sim.onDirectionPressed(Direction.RIGHT)
        repeat(35) { sim.update(0.016f) }
        assertTrue("Player should collect at least one dot", sim.activeDots.size < initialDots)
        assertTrue("Carried souls should rise", sim.carriedSouls > 0)

        sim.activeDots.clear()
        sim.activeEmbers.clear()
        sim.update(0.016f)
        assertEquals(GamePhase.STAGE_CLEAR, sim.phase)
        assertEquals("Labyrinth", sim.getHudSnapshot().nextStageName)

        sim.advanceFromStageClear()
        assertEquals(GamePhase.PLAYING, sim.phase)
        assertEquals(2, sim.stageNumber)
        assertEquals("Labyrinth", sim.maze.layout.name)
        assertEquals(2, sim.activeEmbers.size)
    }

    @Test
    fun powerPelletFrightensNormalEnemiesResistsElitesAwardsBonusAndExpires() {
        // Stage 4 (Fortress) includes both normal enemies and resistant Executioner/Watcher elites
        val sim = GameSimulation()
        sim.transitionToStage(4, grantClearBonus = false)
        assertEquals(2, sim.activeEmbers.size)

        // Activate first Power Pellet
        sim.activatePowerPellet()
        assertEquals(8.0f, sim.player.emberTimer, 0.01f)
        assertEquals(8.0f, sim.player.emberMaxDuration, 0.01f)

        val normalEnemies = sim.enemies.filter { !it.type.powerResistant }
        val resistantEnemies = sim.enemies.filter { it.type.powerResistant }
        assertTrue("Expected normal enemies on Stage 4", normalEnemies.isNotEmpty())
        assertTrue("Expected resistant elites on Stage 4", resistantEnemies.isNotEmpty())

        assertTrue(
            "All non-resistant enemies must be FRIGHTENED",
            normalEnemies.all { it.phase == EnemyAiPhase.FRIGHTENED }
        )
        assertTrue(
            "Resistant elites must NOT be frightened",
            resistantEnemies.none { it.phase == EnemyAiPhase.FRIGHTENED }
        )
        assertTrue(
            "Resistant elites must expose resistance warning",
            resistantEnemies.all { it.resistedPowerWarning }
        )

        // Collecting a second Power Pellet while active extends cleanly without breaking cap
        val beforeExtend = sim.player.emberTimer
        sim.activatePowerPellet()
        assertTrue("Second pellet should extend/refresh timer", sim.player.emberTimer > beforeExtend)
        assertTrue("Extended duration must stay capped", sim.player.emberTimer <= 8.0f * 1.6f + 0.01f)

        // Touching a frightened enemy defeats it for bonus souls and schedules respawn
        val victim = normalEnemies.first()
        val soulsBefore = sim.carriedSouls
        victim.x = sim.player.x
        victim.y = sim.player.y
        victim.tileX = sim.player.tileX
        victim.tileY = sim.player.tileY
        sim.update(0.016f)
        assertEquals(EnemyAiPhase.BANISHED, victim.phase)
        assertTrue("Banished enemy should have positive respawn timer", victim.respawnTimer > 0f)
        assertTrue("Defeating frightened enemy should award bonus souls", sim.carriedSouls > soulsBefore)

        // Fast-forward until power pellet expires; surviving frightened enemies return to ACTIVE
        val steps = ((sim.player.emberTimer / 0.05f).toInt() + 10)
        repeat(steps) { sim.update(0.05f) }
        assertEquals(0f, sim.player.emberTimer, 0.001f)
        assertTrue(
            "No enemies should remain FRIGHTENED after expiry",
            sim.enemies.none { it.phase == EnemyAiPhase.FRIGHTENED }
        )
        assertTrue(
            "Resistance warning should clear after expiry",
            sim.enemies.none { it.resistedPowerWarning }
        )

        // Ember Crystal relic extends base duration by +50% (8s -> 12s)
        val relicSim = GameSimulation(equippedRelics = setOf(RelicId.EMBER_CRYSTAL))
        relicSim.activatePowerPellet()
        assertEquals(12.0f, relicSim.player.emberTimer, 0.01f)
    }

    @Test
    fun retryCurrentLevelPreservesStageAndResetsLevelStateCleanly() {
        val sim = GameSimulation(equippedRelics = setOf(RelicId.HEART_OF_ASH))
        sim.transitionToStage(3, grantClearBonus = false)
        val initialDotCount = sim.activeDots.size
        assertEquals(3, sim.stageNumber)
        assertEquals("Catacombs", sim.maze.layout.name)
        assertEquals(2, sim.activeEmbers.size)

        // Mutate state mid-level: spend HP/Estus/stamina, eat dots & pellet, activate buff
        sim.player.hp = 1
        sim.player.estus = 0
        sim.player.stamina = 15f
        sim.activeDots.remove(sim.activeDots.first())
        sim.activeEmbers.remove(sim.activeEmbers.first())
        sim.activatePowerPellet()
        assertTrue(sim.player.emberTimer > 0f)

        // Retry Stage 3
        sim.retryCurrentLevel()

        assertEquals(GamePhase.PLAYING, sim.phase)
        assertEquals(3, sim.stageNumber)
        assertEquals("Catacombs", sim.maze.layout.name)
        assertEquals(initialDotCount, sim.activeDots.size)
        assertEquals(2, sim.activeEmbers.size)
        assertEquals(4, sim.player.maxHp) // Heart of Ash preserved
        assertEquals(4, sim.player.hp)
        assertEquals(3, sim.player.estus)
        assertEquals(100f, sim.player.stamina, 0.01f)
        assertEquals(0f, sim.player.emberTimer, 0.01f)
        assertTrue("Retry should trigger transition fade", sim.transitionTimer > 0f)
        assertTrue(sim.projectiles.isEmpty())
    }

    @Test
    fun cameraFollowsClampsToBoundsTransformsRoundTripAndCullsTiles() {
        val cam = ArcadeCamera(visibleTilesWide = 11.5f)
        cam.snapTo(13f, 15f)

        // Follow with lookahead moves smoothly toward target facing RIGHT
        val beforeX = cam.camX
        cam.update(targetX = 18f, targetY = 15f, facing = Direction.RIGHT, mazeWidth = 27, mazeHeight = 31, dt = 0.05f)
        assertTrue("Camera should interpolate smoothly right", cam.camX > beforeX && cam.camX < 18.85f)

        // Clamp strictly near top-left corner (no negative empty void)
        cam.snapTo(0f, 0f)
        val topLeft = cam.computeBounds(viewWidth = 460f, viewHeight = 600f, mazeWidth = 27, mazeHeight = 31)
        assertEquals(0f, topLeft.originScreenX, 0.01f)
        assertEquals(0f, topLeft.originScreenY, 0.01f)
        assertEquals(0, topLeft.minCol)
        assertEquals(0, topLeft.minRow)
        assertTrue("Viewport culling should skip far-right tiles", topLeft.maxCol < 26)
        assertTrue("Viewport culling should skip bottom tiles", topLeft.maxRow < 30)

        // Clamp strictly near bottom-right corner
        cam.snapTo(26f, 30f)
        val botRight = cam.computeBounds(viewWidth = 460f, viewHeight = 600f, mazeWidth = 27, mazeHeight = 31)
        assertEquals(27 * botRight.cellSize - 460f, botRight.originScreenX, 0.05f)
        assertEquals(31 * botRight.cellSize - 600f, botRight.originScreenY, 0.05f)

        // World <-> Screen inverse consistency
        val wx = 19.25f
        val wy = 22.75f
        val sx = botRight.worldToScreenX(wx)
        val sy = botRight.worldToScreenY(wy)
        assertEquals(wx, botRight.screenToWorldX(sx), 0.001f)
        assertEquals(wy, botRight.screenToWorldY(sy), 0.001f)
    }

    @Test
    fun combatAbilitiesAndRelicEffectsWork() {
        val baseSim = GameSimulation()
        val boostedSim = GameSimulation(
            equippedRelics = setOf(RelicId.HEART_OF_ASH, RelicId.WINDRUNNERS_CHARM)
        )

        assertEquals(3, baseSim.player.maxHp)
        assertEquals(4, boostedSim.player.maxHp)

        assertTrue(baseSim.triggerDodge())
        assertTrue(boostedSim.triggerDodge())
        assertTrue(
            "Windrunner should leave more stamina after dodge",
            boostedSim.player.stamina > baseSim.player.stamina
        )

        val aegisSim = GameSimulation(equippedRelics = setOf(RelicId.BROKEN_AEGIS))
        assertTrue(baseSim.triggerParry())
        assertTrue(aegisSim.triggerParry())
        assertTrue(
            "Broken Aegis should give wider parry window",
            aegisSim.player.parryTimer > baseSim.player.parryTimer
        )

        assertFalse(baseSim.triggerEstus())
        baseSim.player.hp = 1
        assertTrue(baseSim.triggerEstus())
        assertEquals(2, baseSim.player.hp)
        assertEquals(2, baseSim.player.estus)
    }

    @Test
    fun allSixEnemyTypesAppearAcrossStages() {
        val typesSeen = mutableSetOf<EnemyType>()
        for (stage in 1..6) {
            val maze = MazeDefinitions.parseStage(stage)
            maze.enemySpawns.forEach { (type, _) -> typesSeen.add(type) }
        }
        assertEquals(EnemyType.entries.toSet(), typesSeen)
    }

    @Test
    fun virtualJoystickHandlesDeadZoneEightDirectionsAndSmartDiagonals() {
        val r = 100f

        val neutral = JoystickInput.resolve(10f, -8f, maxRadius = r)
        assertEquals(JoystickOctant.NEUTRAL, neutral.octant)
        assertEquals(null, neutral.gridDirection)

        assertEquals(Direction.RIGHT, JoystickInput.resolve(80f, 0f, r).gridDirection)
        assertEquals(Direction.LEFT, JoystickInput.resolve(-80f, 5f, r).gridDirection)
        assertEquals(Direction.UP, JoystickInput.resolve(0f, -80f, r).gridDirection)
        assertEquals(Direction.DOWN, JoystickInput.resolve(5f, 80f, r).gridDirection)

        assertEquals(JoystickOctant.NE, JoystickInput.resolve(60f, -60f, r).octant)
        assertEquals(JoystickOctant.NW, JoystickInput.resolve(-60f, -60f, r).octant)
        assertEquals(JoystickOctant.SE, JoystickInput.resolve(60f, 60f, r).octant)
        assertEquals(JoystickOctant.SW, JoystickInput.resolve(-60f, 60f, r).octant)

        val cornerUp = JoystickInput.resolve(
            dx = 65f,
            dy = -55f,
            maxRadius = r,
            currentDir = Direction.RIGHT,
            canMove = { it == Direction.UP || it == Direction.RIGHT }
        )
        assertEquals(Direction.UP, cornerUp.gridDirection)

        val cornerLeft = JoystickInput.resolve(
            dx = -55f,
            dy = -65f,
            maxRadius = r,
            currentDir = Direction.UP,
            canMove = { it == Direction.LEFT || it == Direction.UP }
        )
        assertEquals(Direction.LEFT, cornerLeft.gridDirection)
    }

    @Test
    fun actionCooldownsExposeCorrectHudReadinessState() {
        val sim = GameSimulation()
        val initial = sim.getHudSnapshot()
        assertTrue(initial.canDodge)
        assertTrue(initial.canParry)
        assertEquals(0f, initial.dodgeCooldownFrac, 0.001f)
        assertEquals(0f, initial.parryCooldownFrac, 0.001f)

        assertTrue(sim.triggerDodge())
        val afterDodge = sim.getHudSnapshot()
        assertFalse(afterDodge.canDodge)
        assertTrue(afterDodge.dodgeCooldownFrac > 0.5f)

        assertTrue(sim.triggerParry())
        val afterParry = sim.getHudSnapshot()
        assertFalse(afterParry.canParry)
        assertTrue(afterParry.parryCooldownFrac > 0.5f)

        repeat(60) { sim.update(0.016f) }
        val recovered = sim.getHudSnapshot()
        assertTrue(recovered.canDodge)
        assertTrue(recovered.canParry)
        assertEquals(0f, recovered.dodgeCooldownFrac, 0.001f)
        assertEquals(0f, recovered.parryCooldownFrac, 0.001f)
    }
}
