package com.example.game

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sign

/**
 * Single authoritative gameplay simulation for PAC SOULS.
 * Completely decoupled from Jetpack Compose and Android APIs.
 * World coordinates are always in maze tile units; the rendering camera never alters physics.
 */
class GameSimulation(
    private var equippedRelics: Set<RelicId> = emptySet(),
    var basePowerPelletDuration: Float = 8.0f,
    private val onEnemyDiscovered: (EnemyType) -> Unit = {},
    private val onEnemyDefeated: (EnemyType) -> Unit = {},
    private val onRunEnded: (bankedDelta: Int, bestStage: Int, bestScore: Int) -> Unit = { _, _, _ -> },
    private val onStageCleared: (newBestStage: Int, bankedBonus: Int, bestScore: Int) -> Unit = { _, _, _ -> }
) {
    var phase: GamePhase = GamePhase.PLAYING
        private set

    var stageNumber: Int = 1
        private set

    var maze: ParsedMaze = MazeDefinitions.parseStage(1)
        private set

    val activeDots: MutableSet<Int> = mutableSetOf()
    val activeEmbers: MutableSet<Int> = mutableSetOf() // Exactly 2 Power Pellets at stage start
    var exploredTiles: BooleanArray = BooleanArray(MazeDefinitions.GRID_WIDTH * MazeDefinitions.GRID_HEIGHT)
        private set

    var dotsTotalAtStart: Int = 0
        private set

    var player: PlayerState = createPlayer(maze.playerSpawn)
        private set

    val enemies: MutableList<EnemyState> = mutableListOf()
    val projectiles: MutableList<ProjectileState> = mutableListOf()
    val callouts: MutableList<FloatingCallout> = mutableListOf()

    val camera: ArcadeCamera = ArcadeCamera()

    var carriedSouls: Int = 0
        private set
    var score: Int = 0
        private set

    var lastDeathSoulsSaved: Int = 0
        private set
    var lastDeathSoulsLost: Int = 0
        private set

    var elapsedTime: Float = 0f
        private set
    var shakeTimer: Float = 0f
        private set
    var shakeIntensity: Float = 0f
        private set
    var hitstopTimer: Float = 0f
        private set
    var screenFlashAlpha: Float = 0f
        private set
    var screenFlashColorArgb: Long = 0xFFF5C542
        private set
    var transitionTimer: Float = 0f
        private set
    private val transitionDuration: Float = 0.65f

    var currentSectionIndex: Int = 0
        private set
    var sectionBannerText: String? = null
        private set
    private var sectionBannerTimer: Float = 0f

    private var powerPelletCombo: Int = 0
    private var attackDirectorCooldown: Float = 0.6f
    private var nextProjectileId = 1
    private val heldDirections = ArrayDeque<Direction>()
    private val pendingEvents = ArrayDeque<GameEvent>()
    private val enemyStepCooldowns = mutableMapOf<Int, Int>()
    private val discoveredThisRun = mutableSetOf<EnemyType>()
    private var bestStageSeen = 1

    // Base tuning constants (overridden by relics)
    private val basePlayerSpeed = 4.65f
    private val dodgeSpeed = 11.4f
    private val dodgeDuration = 0.19f
    private val dodgeCooldownDuration = 0.36f
    private val parryCooldownDuration = 0.42f
    private val baseParryWindow = 0.28f
    private val basePerfectParryWindow = 0.13f
    private val baseDodgeStaminaCost = 32f
    private val baseParryStaminaCost = 14f
    private val staminaRegenPerSec = 27f

    init {
        startNewRun()
    }

    fun updateRelics(relics: Set<RelicId>) {
        equippedRelics = relics
        val targetMaxHp = computeMaxHp()
        player.maxHp = targetMaxHp
        if (player.hp > targetMaxHp) player.hp = targetMaxHp
        player.parryWindowDuration = computeParryWindow()
    }

    fun startNewRun() {
        heldDirections.clear()
        pendingEvents.clear()
        callouts.clear()
        carriedSouls = 0
        score = 0
        lastDeathSoulsSaved = 0
        lastDeathSoulsLost = 0
        bestStageSeen = 1
        discoveredThisRun.clear()
        elapsedTime = 0f
        hitstopTimer = 0f
        shakeTimer = 0f
        screenFlashAlpha = 0f
        powerPelletCombo = 0
        attackDirectorCooldown = 0.8f

        val maxHp = computeMaxHp()
        player = createPlayer(MazeDefinitions.parseStage(1).playerSpawn).apply {
            this.maxHp = maxHp
            this.hp = maxHp
            this.estus = 3
            this.maxEstus = 3
            this.parryWindowDuration = computeParryWindow()
        }

        loadStageInternal(targetStage = 1, keepDotsFilter = null, preserveVitals = true)
        phase = GamePhase.PLAYING
        transitionTimer = 0.45f
    }

    /**
     * Retry the EXACT current level after dying without sending the player back to Stage 1
     * or wiping persistent progression/relics/bestiary.
     */
    fun retryCurrentLevel() {
        heldDirections.clear()
        pendingEvents.clear()
        callouts.clear()
        hitstopTimer = 0f
        shakeTimer = 0f
        screenFlashAlpha = 0f
        powerPelletCombo = 0
        attackDirectorCooldown = 0.9f
        lastDeathSoulsSaved = 0
        lastDeathSoulsLost = 0

        val maxHp = computeMaxHp()
        player.maxHp = maxHp
        player.hp = maxHp
        player.estus = 3
        player.maxEstus = 3
        player.stamina = player.maxStamina
        player.emberTimer = 0f
        player.emberMaxDuration = computePowerPelletDuration()
        player.dodgeTimer = 0f
        player.dodgeCooldown = 0f
        player.parryTimer = 0f
        player.parryCooldown = 0f
        player.invulnTimer = 1.25f

        loadStageInternal(targetStage = stageNumber, keepDotsFilter = null, preserveVitals = true)
        phase = GamePhase.PLAYING
        transitionTimer = transitionDuration
        emit(GameEvent.LEVEL_RETRY)
        showSectionBanner("RETRY · ${maze.layout.name.uppercase()}")
        addCallout("RISE AGAIN", player.x, player.y - 0.8f, 0xFFF5C542, 1.3f)
    }

    fun resumeSavedRun(snapshot: SavedRunSnapshot) {
        heldDirections.clear()
        pendingEvents.clear()
        callouts.clear()
        carriedSouls = snapshot.carriedSouls
        score = snapshot.score
        lastDeathSoulsSaved = 0
        lastDeathSoulsLost = 0
        bestStageSeen = snapshot.stageNumber.coerceAtLeast(1)
        discoveredThisRun.clear()

        val maxHp = computeMaxHp().coerceAtLeast(snapshot.maxHp).coerceAtMost(5)
        player = createPlayer(MazeDefinitions.parseStage(snapshot.stageNumber).playerSpawn).apply {
            this.maxHp = maxHp
            this.hp = snapshot.hp.coerceIn(1, maxHp)
            this.estus = snapshot.estus.coerceIn(0, 3)
            this.maxEstus = 3
            this.parryWindowDuration = computeParryWindow()
        }

        loadStageInternal(
            targetStage = snapshot.stageNumber,
            keepDotsFilter = snapshot.collectedDots,
            preserveVitals = true
        )
        phase = GamePhase.PLAYING
        transitionTimer = 0.4f
    }

    fun toSavedRunSnapshot(): SavedRunSnapshot? {
        if (phase == GamePhase.DEAD) return null
        val collected = (maze.initialDots + maze.initialEmbers) - (activeDots + activeEmbers)
        return SavedRunSnapshot(
            stageNumber = stageNumber,
            carriedSouls = carriedSouls,
            score = score,
            hp = player.hp,
            maxHp = player.maxHp,
            estus = player.estus,
            collectedDots = collected
        )
    }

    /**
     * Authoritative single stage transition function used by normal completion & dev skip.
     */
    fun transitionToStage(targetStage: Int, grantClearBonus: Boolean = true) {
        val next = targetStage.coerceAtLeast(1)
        if (grantClearBonus) {
            val bonus = applySoulMultiplier(140 + stageNumber * 40)
            carriedSouls += bonus
            score += bonus * 2
            player.estus = (player.estus + 1).coerceAtMost(player.maxEstus)
            if (next > bestStageSeen) bestStageSeen = next
            onStageCleared(bestStageSeen, bonus / 2, score)
        } else {
            if (next > bestStageSeen) bestStageSeen = next
        }

        loadStageInternal(targetStage = next, keepDotsFilter = null, preserveVitals = true)
        phase = GamePhase.PLAYING
        transitionTimer = 0.55f
        showSectionBanner(maze.layout.sectionAtRow(player.tileY).name.uppercase())
        addCallout(
            text = "${maze.layout.name.uppercase()}!",
            x = player.x,
            y = player.y - 0.8f,
            colorArgb = 0xFF38BDF8,
            duration = 1.4f
        )
    }

    fun advanceFromStageClear() {
        if (phase == GamePhase.STAGE_CLEAR) {
            transitionToStage(stageNumber + 1, grantClearBonus = true)
        }
    }

    fun advanceStageForDev() {
        transitionToStage(stageNumber + 1, grantClearBonus = false)
    }

    fun pause() {
        if (phase == GamePhase.PLAYING) {
            phase = GamePhase.PAUSED
            heldDirections.clear()
        }
    }

    fun resume() {
        if (phase == GamePhase.PAUSED) {
            phase = GamePhase.PLAYING
        }
    }

    fun onDirectionPressed(dir: Direction) {
        heldDirections.remove(dir)
        heldDirections.addFirst(dir)
        player.bufferedDir = dir
    }

    fun onDirectionReleased(dir: Direction) {
        heldDirections.remove(dir)
    }

    fun clearHeldDirections() {
        heldDirections.clear()
    }

    fun triggerDodge(): Boolean {
        if (phase != GamePhase.PLAYING) return false
        if (player.dodgeTimer > 0f || player.dodgeCooldown > 0f) return false
        val cost = computeDodgeStaminaCost()
        if (player.stamina < cost) return false

        player.stamina = (player.stamina - cost).coerceAtLeast(0f)
        player.dodgeDir = heldDirections.firstOrNull() ?: player.bufferedDir ?: player.dir
        player.dir = player.dodgeDir
        player.dodgeTimer = dodgeDuration
        player.dodgeCooldown = dodgeCooldownDuration
        player.invulnTimer = maxOf(player.invulnTimer, dodgeDuration + 0.08f)
        emit(GameEvent.DODGE)
        addCallout("DASH", player.x, player.y - 0.6f, 0xFF38BDF8, 0.45f)
        return true
    }

    fun triggerParry(): Boolean {
        if (phase != GamePhase.PLAYING) return false
        if (player.parryTimer > 0f || player.parryCooldown > 0f) return false
        if (player.stamina < baseParryStaminaCost) return false

        player.stamina = (player.stamina - baseParryStaminaCost).coerceAtLeast(0f)
        player.parryWindowDuration = computeParryWindow()
        player.parryTimer = player.parryWindowDuration
        player.parryCooldown = parryCooldownDuration
        emit(GameEvent.PARRY_ATTEMPT)
        return true
    }

    fun triggerEstus(): Boolean {
        if (phase != GamePhase.PLAYING) return false
        if (player.estus <= 0 || player.hp >= player.maxHp) return false

        player.estus -= 1
        player.hp = (player.hp + 1).coerceAtMost(player.maxHp)
        player.estusFlashTimer = 0.55f
        emit(GameEvent.ESTUS_DRINK)
        addCallout("+1 HP", player.x, player.y - 0.6f, 0xFF10B981, 0.75f)
        flashScreen(0xFF10B981, 0.22f)
        return true
    }

    fun canMoveFromPlayerTile(dir: Direction): Boolean {
        return maze.isWalkable(player.tileX + dir.dx, player.tileY + dir.dy)
    }

    fun drainEvents(): List<GameEvent> {
        if (pendingEvents.isEmpty()) return emptyList()
        val list = pendingEvents.toList()
        pendingEvents.clear()
        return list
    }

    fun getHudSnapshot(): HudSnapshot {
        val nextLayout = MazeDefinitions.layoutForStage(stageNumber + 1)
        val remaining = activeDots.size + activeEmbers.size
        val dodgeCost = computeDodgeStaminaCost()
        val sectionMeta = maze.layout.sectionAtRow(player.tileY)
        return HudSnapshot(
            phase = phase,
            stageNumber = stageNumber,
            stageName = maze.layout.name,
            sectionName = sectionMeta.name,
            sectionIndex = sectionMeta.index,
            sectionBannerText = if (sectionBannerTimer > 0f) sectionBannerText else null,
            cycleNumber = MazeDefinitions.cycleForStage(stageNumber),
            nextStageName = nextLayout.name,
            hp = player.hp,
            maxHp = player.maxHp,
            estus = player.estus,
            maxEstus = player.maxEstus,
            stamina = player.stamina,
            maxStamina = player.maxStamina,
            carriedSouls = carriedSouls,
            score = score,
            dotsRemaining = remaining,
            dotsTotal = dotsTotalAtStart,
            powerPelletsRemaining = activeEmbers.size,
            emberRemaining = player.emberTimer,
            emberMaxDuration = player.emberMaxDuration,
            lastDeathSoulsSaved = lastDeathSoulsSaved,
            lastDeathSoulsLost = lastDeathSoulsLost,
            dodgeCooldownFrac = (player.dodgeCooldown / dodgeCooldownDuration).coerceIn(0f, 1f),
            parryCooldownFrac = (player.parryCooldown / parryCooldownDuration).coerceIn(0f, 1f),
            canDodge = player.dodgeTimer <= 0f && player.dodgeCooldown <= 0f && player.stamina >= dodgeCost,
            canParry = player.parryTimer <= 0f && player.parryCooldown <= 0f && player.stamina >= baseParryStaminaCost,
            transitionAlpha = (transitionTimer / transitionDuration).coerceIn(0f, 1f)
        )
    }

    fun update(rawDt: Float) {
        val dt = rawDt.coerceIn(0f, 0.05f)
        elapsedTime += dt

        if (screenFlashAlpha > 0f) {
            screenFlashAlpha = (screenFlashAlpha - dt * 2.2f).coerceAtLeast(0f)
        }
        if (shakeTimer > 0f) {
            shakeTimer = (shakeTimer - dt).coerceAtLeast(0f)
        }
        if (transitionTimer > 0f) {
            transitionTimer = (transitionTimer - dt).coerceAtLeast(0f)
        }
        if (sectionBannerTimer > 0f) {
            sectionBannerTimer = (sectionBannerTimer - dt).coerceAtLeast(0f)
            if (sectionBannerTimer <= 0f) sectionBannerText = null
        }

        updateCallouts(dt)

        if (phase != GamePhase.PLAYING) return

        // Always update follow camera smoothly in world space
        camera.update(
            targetX = player.x,
            targetY = player.y,
            facing = player.dir,
            mazeWidth = maze.width,
            mazeHeight = maze.height,
            dt = dt
        )

        if (hitstopTimer > 0f) {
            hitstopTimer = (hitstopTimer - dt).coerceAtLeast(0f)
            return
        }

        if (attackDirectorCooldown > 0f) {
            attackDirectorCooldown = (attackDirectorCooldown - dt).coerceAtLeast(0f)
        }

        val wasPowered = player.emberTimer > 0f
        updatePlayer(dt)
        if (wasPowered && player.emberTimer <= 0f) {
            onPowerPelletExpired()
        }

        revealAroundPlayer()
        checkSectionTransition()
        updateCollectibles()
        updateEnemies(dt)
        updateProjectiles(dt)
        checkStageCompletion()
    }

    // --- Power Pellet Handling ---

    fun activatePowerPellet() {
        val duration = computePowerPelletDuration()
        val alreadyActive = player.emberTimer > 0f
        if (alreadyActive) {
            // Sensibly extend/refresh without stacking broken overlapping effects
            player.emberTimer = (maxOf(player.emberTimer, duration) + duration * 0.45f)
                .coerceAtMost(duration * 1.6f)
        } else {
            player.emberTimer = duration
            powerPelletCombo = 0
        }
        player.emberMaxDuration = maxOf(duration, player.emberTimer)

        for (enemy in enemies) {
            if (enemy.phase == EnemyAiPhase.BANISHED) continue
            if (enemy.type.powerResistant) {
                enemy.resistedPowerWarning = true
                if (enemy.phase == EnemyAiPhase.TELEGRAPH) {
                    enemy.phase = EnemyAiPhase.ACTIVE
                }
                addCallout("RESIST!", enemy.x, enemy.y - 0.7f, 0xFFF59E0B, 1.1f)
            } else {
                enemy.resistedPowerWarning = false
                enemy.phase = EnemyAiPhase.FRIGHTENED
                enemy.phaseTimer = player.emberTimer
                enemy.dir = enemy.dir.opposite()
            }
        }
    }

    private fun onPowerPelletExpired() {
        powerPelletCombo = 0
        for (enemy in enemies) {
            enemy.resistedPowerWarning = false
            if (enemy.phase == EnemyAiPhase.FRIGHTENED) {
                enemy.phase = EnemyAiPhase.ACTIVE
                enemy.actionCooldown = 1.1f
            }
        }
    }

    // --- Internal Helpers ---

    private fun computeMaxHp(): Int {
        val bonus = if (RelicId.HEART_OF_ASH in equippedRelics) 1 else 0
        return (3 + bonus).coerceAtMost(5)
    }

    private fun computeDodgeStaminaCost(): Float {
        return if (RelicId.WINDRUNNERS_CHARM in equippedRelics) {
            baseDodgeStaminaCost * 0.6f
        } else {
            baseDodgeStaminaCost
        }
    }

    private fun computeParryWindow(): Float {
        return if (RelicId.BROKEN_AEGIS in equippedRelics) {
            baseParryWindow * 1.6f
        } else {
            baseParryWindow
        }
    }

    private fun computePerfectParryWindow(): Float {
        return if (RelicId.BROKEN_AEGIS in equippedRelics) {
            basePerfectParryWindow * 1.7f
        } else {
            basePerfectParryWindow
        }
    }

    private fun computePowerPelletDuration(): Float {
        return if (RelicId.EMBER_CRYSTAL in equippedRelics) {
            basePowerPelletDuration * 1.5f
        } else {
            basePowerPelletDuration
        }
    }

    private fun applySoulMultiplier(amount: Int): Int {
        return if (RelicId.SOUL_HARVESTER in equippedRelics) {
            (amount * 1.35f).roundToInt()
        } else {
            amount
        }
    }

    private fun createPlayer(spawn: GridPos): PlayerState {
        return PlayerState(
            x = spawn.x.toFloat(),
            y = spawn.y.toFloat(),
            tileX = spawn.x,
            tileY = spawn.y,
            emberMaxDuration = computePowerPelletDuration()
        )
    }

    private fun loadStageInternal(
        targetStage: Int,
        keepDotsFilter: Set<Int>?,
        preserveVitals: Boolean
    ) {
        stageNumber = targetStage
        maze = MazeDefinitions.parseStage(targetStage)
        exploredTiles = BooleanArray(maze.width * maze.height)
        activeDots.clear()
        activeEmbers.clear()
        activeDots.addAll(maze.initialDots)
        activeEmbers.addAll(maze.initialEmbers)
        dotsTotalAtStart = activeDots.size + activeEmbers.size

        if (keepDotsFilter != null) {
            activeDots.removeAll(keepDotsFilter)
            activeEmbers.removeAll(keepDotsFilter)
            if (activeDots.isEmpty() && activeEmbers.isEmpty()) {
                activeDots.addAll(maze.initialDots)
                activeEmbers.addAll(maze.initialEmbers)
            }
        }

        val prevHp = player.hp
        val prevMaxHp = player.maxHp
        val prevEstus = player.estus
        player = createPlayer(maze.playerSpawn).apply {
            maxHp = if (preserveVitals) prevMaxHp else computeMaxHp()
            hp = if (preserveVitals) prevHp.coerceIn(1, maxHp) else maxHp
            estus = if (preserveVitals) prevEstus.coerceIn(0, 3) else 3
            parryWindowDuration = computeParryWindow()
            invulnTimer = 1.0f
            emberTimer = 0f
            emberMaxDuration = computePowerPelletDuration()
        }

        currentSectionIndex = maze.sectionIndexAt(player.tileY)
        camera.snapTo(player.x, player.y)
        revealAroundPlayer()

        projectiles.clear()
        enemies.clear()
        enemyStepCooldowns.clear()
        maze.enemySpawns.forEachIndexed { idx, (type, pos) ->
            enemies.add(
                EnemyState(
                    id = idx + 1,
                    type = type,
                    spawnX = pos.x,
                    spawnY = pos.y,
                    x = pos.x.toFloat(),
                    y = pos.y.toFloat(),
                    tileX = pos.x,
                    tileY = pos.y,
                    dir = if (idx % 2 == 0) Direction.LEFT else Direction.RIGHT,
                    actionCooldown = 1.4f + idx * 0.55f, // staggered initial attack timers
                    animPhase = idx * 0.9f
                )
            )
            if (discoveredThisRun.add(type)) {
                onEnemyDiscovered(type)
            }
        }
    }

    private fun revealAroundPlayer() {
        val radius = 5
        for (dy in -radius..radius) {
            val ty = player.tileY + dy
            if (ty !in 0 until maze.height) continue
            for (dx in -radius..radius) {
                val tx = player.tileX + dx
                if (tx !in 0 until maze.width) continue
                exploredTiles[maze.encode(tx, ty)] = true
            }
        }
    }

    private fun checkSectionTransition() {
        val newSection = maze.sectionIndexAt(player.tileY)
        if (newSection != currentSectionIndex) {
            currentSectionIndex = newSection
            val meta = maze.layout.sections[newSection]
            showSectionBanner(meta.name.uppercase())
        }
    }

    private fun showSectionBanner(text: String) {
        sectionBannerText = text
        sectionBannerTimer = 2.0f
    }

    private fun updatePlayer(dt: Float) {
        if (player.dodgeCooldown > 0f) player.dodgeCooldown = (player.dodgeCooldown - dt).coerceAtLeast(0f)
        if (player.parryCooldown > 0f) player.parryCooldown = (player.parryCooldown - dt).coerceAtLeast(0f)
        if (player.parryTimer > 0f) player.parryTimer = (player.parryTimer - dt).coerceAtLeast(0f)
        if (player.invulnTimer > 0f) player.invulnTimer = (player.invulnTimer - dt).coerceAtLeast(0f)
        if (player.estusFlashTimer > 0f) player.estusFlashTimer = (player.estusFlashTimer - dt).coerceAtLeast(0f)
        if (player.emberTimer > 0f) player.emberTimer = (player.emberTimer - dt).coerceAtLeast(0f)

        if (player.dodgeTimer <= 0f) {
            player.stamina = (player.stamina + staminaRegenPerSec * dt).coerceAtMost(player.maxStamina)
        }

        heldDirections.firstOrNull()?.let { player.bufferedDir = it }

        if (player.dodgeTimer > 0f) {
            player.dodgeTimer = (player.dodgeTimer - dt).coerceAtLeast(0f)
            moveEntityAlongDirection(
                currentX = player.x,
                currentY = player.y,
                dir = player.dodgeDir,
                distance = dodgeSpeed * dt
            ) { nx, ny, blocked ->
                player.x = nx
                player.y = ny
                player.tileX = nx.roundToInt().coerceIn(0, maze.width - 1)
                player.tileY = ny.roundToInt().coerceIn(0, maze.height - 1)
                if (blocked) player.dodgeTimer = 0f
            }
            player.moving = true
            player.mouthPhase += dt * 16f
            return
        }

        val speed = basePlayerSpeed * if (player.emberTimer > 0f) 1.15f else 1.0f
        val moveStep = speed * dt

        val buffered = player.bufferedDir
        if (buffered != null && buffered == player.dir.opposite()) {
            if (canStepFrom(player.x.roundToInt(), player.y.roundToInt(), buffered)) {
                player.dir = buffered
            }
        }

        val centerX = player.x.roundToInt()
        val centerY = player.y.roundToInt()
        val distToCenter = hypot(player.x - centerX, player.y - centerY)
        if (buffered != null && buffered != player.dir && distToCenter <= 0.28f) {
            if (canStepFrom(centerX, centerY, buffered)) {
                if (buffered.dx != 0) player.y = centerY.toFloat()
                if (buffered.dy != 0) player.x = centerX.toFloat()
                player.dir = buffered
            }
        }

        if (heldDirections.isEmpty() && player.bufferedDir == null) {
            player.moving = false
            return
        }

        moveEntityAlongDirection(
            currentX = player.x,
            currentY = player.y,
            dir = player.dir,
            distance = moveStep
        ) { nx, ny, blocked ->
            val moved = abs(nx - player.x) + abs(ny - player.y) > 0.0001f
            player.x = nx
            player.y = ny
            player.tileX = nx.roundToInt().coerceIn(0, maze.width - 1)
            player.tileY = ny.roundToInt().coerceIn(0, maze.height - 1)
            player.moving = moved && !blocked
            if (blocked && buffered != null && buffered != player.dir && canStepFrom(player.tileX, player.tileY, buffered)) {
                player.x = player.tileX.toFloat()
                player.y = player.tileY.toFloat()
                player.dir = buffered
            }
        }

        if (player.moving) {
            player.mouthPhase += dt * 11f
        }
    }

    private fun moveEntityAlongDirection(
        currentX: Float,
        currentY: Float,
        dir: Direction,
        distance: Float,
        onResult: (Float, Float, Boolean) -> Unit
    ) {
        var nx = currentX + dir.dx * distance
        var ny = currentY + dir.dy * distance
        val tx = currentX.roundToInt()
        val ty = currentY.roundToInt()
        var blocked = false

        when (dir) {
            Direction.LEFT -> {
                if (!maze.isWalkable(tx - 1, ty) && nx < tx.toFloat()) {
                    nx = tx.toFloat()
                    blocked = true
                } else if (maze.isWalkable(tx - 1, ty) && nx < -0.49f) {
                    nx = maze.width - 0.5f
                }
            }
            Direction.RIGHT -> {
                if (!maze.isWalkable(tx + 1, ty) && nx > tx.toFloat()) {
                    nx = tx.toFloat()
                    blocked = true
                } else if (maze.isWalkable(tx + 1, ty) && nx > maze.width - 0.51f) {
                    nx = -0.49f
                }
            }
            Direction.UP -> {
                if (!maze.isWalkable(tx, ty - 1) && ny < ty.toFloat()) {
                    ny = ty.toFloat()
                    blocked = true
                }
            }
            Direction.DOWN -> {
                if (!maze.isWalkable(tx, ty + 1) && ny > ty.toFloat()) {
                    ny = ty.toFloat()
                    blocked = true
                }
            }
        }

        val checkX = nx.roundToInt()
        val checkY = ny.roundToInt()
        if (!maze.isWalkable(checkX, checkY)) {
            nx = tx.toFloat()
            ny = ty.toFloat()
            blocked = true
        }

        onResult(nx, ny, blocked)
    }

    private fun canStepFrom(tx: Int, ty: Int, dir: Direction): Boolean {
        return maze.isWalkable(tx + dir.dx, ty + dir.dy)
    }

    private fun updateCollectibles() {
        val code = maze.encode(player.tileX, player.tileY)
        val dist = hypot(player.x - player.tileX, player.y - player.tileY)
        if (dist > 0.44f) return

        if (activeDots.remove(code)) {
            val gain = applySoulMultiplier(10)
            carriedSouls += gain
            score += gain
            emit(GameEvent.DOT_COLLECTED)
        } else if (activeEmbers.remove(code)) {
            val gain = applySoulMultiplier(75)
            carriedSouls += gain
            score += gain * 2
            activatePowerPellet()
            emit(GameEvent.EMBER_COLLECTED)
            addCallout("INVINCIBLE!", player.x, player.y - 0.75f, 0xFFF5C542, 1.25f)
            flashScreen(0xFFF5C542, 0.28f)
        }
    }

    private fun requestDirectorSlot(cooldown: Float = 0.85f): Boolean {
        if (attackDirectorCooldown > 0f) return false
        attackDirectorCooldown = cooldown
        return true
    }

    private fun updateEnemies(dt: Float) {
        val cycleScale = 1f + (MazeDefinitions.cycleForStage(stageNumber) - 1) * 0.14f
        val stageSpeedScale = (1f + (stageNumber - 1) * 0.03f).coerceAtMost(1.32f)
        val playerPowerActive = player.emberTimer > 0f

        for (enemy in enemies) {
            enemy.animPhase += dt * 5f

            if (enemy.phase == EnemyAiPhase.BANISHED) {
                enemy.respawnTimer -= dt
                if (enemy.respawnTimer <= 0f) {
                    enemy.x = enemy.spawnX.toFloat()
                    enemy.y = enemy.spawnY.toFloat()
                    enemy.tileX = enemy.spawnX
                    enemy.tileY = enemy.spawnY
                    enemy.hp = enemy.maxHp
                    enemy.phase = if (playerPowerActive && !enemy.type.powerResistant) {
                        EnemyAiPhase.FRIGHTENED
                    } else {
                        EnemyAiPhase.ACTIVE
                    }
                    enemy.actionCooldown = 1.6f
                    enemy.enraged = false
                    enemy.stuckTimer = 0f
                }
                continue
            }

            if (enemy.phase == EnemyAiPhase.STUNNED) {
                enemy.phaseTimer -= dt
                if (enemy.phaseTimer <= 0f) {
                    enemy.phase = if (playerPowerActive && !enemy.type.powerResistant) {
                        EnemyAiPhase.FRIGHTENED
                    } else {
                        EnemyAiPhase.ACTIVE
                    }
                    enemy.actionCooldown = 1.2f
                }
                checkPlayerEnemyContact(enemy)
                continue
            }

            // Anti-stuck safeguard on large multi-section dungeons
            val curCode = maze.encode(enemy.tileX, enemy.tileY)
            if (curCode == enemy.lastTileCode && enemy.phase == EnemyAiPhase.ACTIVE) {
                enemy.stuckTimer += dt
                if (enemy.stuckTimer > 1.4f) {
                    val alt = Direction.entries.filter { canStepFrom(enemy.tileX, enemy.tileY, it) }
                    if (alt.isNotEmpty()) {
                        enemy.dir = alt[(enemy.id + elapsedTime.toInt()) % alt.size]
                        enemy.x = enemy.tileX.toFloat()
                        enemy.y = enemy.tileY.toFloat()
                    }
                    enemy.stuckTimer = 0f
                }
            } else {
                enemy.lastTileCode = curCode
                enemy.stuckTimer = 0f
            }

            // Frightened mode for non-resistant enemies during Power Pellet
            if (enemy.phase == EnemyAiPhase.FRIGHTENED) {
                val fleeSpeed = enemy.type.baseSpeed * 0.62f
                stepChaseEnemy(enemy, fleeSpeed, dt, GridPos(player.tileX, player.tileY), flee = true)
                checkPlayerEnemyContact(enemy)
                continue
            }

            val powerSlow = if (playerPowerActive && enemy.type.powerResistant) 0.78f else 1.0f
            val baseSpeed = enemy.type.baseSpeed * stageSpeedScale *
                (if (enemy.enraged) 1.22f else 1.0f) *
                powerSlow *
                cycleScale.coerceAtMost(1.32f)

            enemy.actionCooldown = (enemy.actionCooldown - dt).coerceAtLeast(0f)

            when (enemy.type) {
                EnemyType.HUNTER -> updateHunter(enemy, baseSpeed, dt)
                EnemyType.WRAITH -> updateWraith(enemy, baseSpeed, dt)
                EnemyType.SENTINEL -> updateSentinel(enemy, baseSpeed, dt)
                EnemyType.REAPER -> updateReaper(enemy, baseSpeed, dt)
                EnemyType.WATCHER -> updateWatcher(enemy, baseSpeed, dt)
                EnemyType.EXECUTIONER -> updateExecutioner(enemy, baseSpeed, dt)
            }

            checkPlayerEnemyContact(enemy)
        }
    }

    private fun countOpenDirs(tx: Int, ty: Int): Int {
        return Direction.entries.count { canStepFrom(tx, ty, it) }
    }

    private fun updateHunter(enemy: EnemyState, speed: Float, dt: Float) {
        val dist = hypot(enemy.x - player.x, enemy.y - player.y)
        val playerCornered = countOpenDirs(player.tileX, player.tileY) <= 2
        // Predict 2 tiles ahead when pursuing from mid-range
        val target = if (dist > 3.5f) {
            GridPos(
                (player.tileX + player.dir.dx * 2).coerceIn(1, maze.width - 2),
                (player.tileY + player.dir.dy * 2).coerceIn(1, maze.height - 2)
            ).takeIf { maze.isWalkable(it.x, it.y) } ?: GridPos(player.tileX, player.tileY)
        } else {
            GridPos(player.tileX, player.tileY)
        }

        when (enemy.phase) {
            EnemyAiPhase.ACTIVE -> {
                val triggerRange = if (playerCornered) 3.0f else 2.4f
                if (dist < triggerRange && enemy.actionCooldown <= 0f && player.emberTimer <= 0f && requestDirectorSlot(0.75f)) {
                    enemy.phase = EnemyAiPhase.TELEGRAPH
                    enemy.phaseTimer = if (playerCornered) 0.36f else 0.44f
                    enemy.chargeDir = pickDirectionToward(enemy.tileX, enemy.tileY, player.tileX, player.tileY)
                    emit(GameEvent.ENEMY_TELEGRAPH)
                } else {
                    stepChaseEnemy(enemy, speed, dt, target)
                }
            }
            EnemyAiPhase.TELEGRAPH -> {
                enemy.phaseTimer -= dt
                if (enemy.phaseTimer <= 0f) {
                    enemy.phase = EnemyAiPhase.ACTION
                    enemy.phaseTimer = 0.28f
                }
            }
            EnemyAiPhase.ACTION -> {
                enemy.phaseTimer -= dt
                moveEntityAlongDirection(enemy.x, enemy.y, enemy.chargeDir, speed * 2.15f * dt) { nx, ny, blocked ->
                    enemy.x = nx
                    enemy.y = ny
                    enemy.tileX = nx.roundToInt().coerceIn(0, maze.width - 1)
                    enemy.tileY = ny.roundToInt().coerceIn(0, maze.height - 1)
                    if (blocked) enemy.phaseTimer = 0f
                }
                if (enemy.phaseTimer <= 0f) {
                    enemy.phase = EnemyAiPhase.ACTIVE
                    enemy.actionCooldown = if (playerCornered) 1.3f else 1.85f
                }
            }
            else -> {}
        }
    }

    private fun updateWraith(enemy: EnemyState, speed: Float, dt: Float) {
        when (enemy.phase) {
            EnemyAiPhase.ACTIVE -> {
                val dist = hypot(enemy.x - player.x, enemy.y - player.y)
                if (enemy.actionCooldown <= 0f && dist in 2.2f..11f && player.emberTimer <= 0f && requestDirectorSlot(0.95f)) {
                    val candidate = findAmbushTeleportTile()
                    enemy.telegraphTargetX = candidate.x.toFloat()
                    enemy.telegraphTargetY = candidate.y.toFloat()
                    enemy.phase = EnemyAiPhase.TELEGRAPH
                    enemy.phaseTimer = (0.95f - stageNumber * 0.03f).coerceAtLeast(0.72f)
                    emit(GameEvent.ENEMY_TELEGRAPH)
                } else {
                    // Flank on perpendicular approach instead of blindly tailing
                    val flank = GridPos(
                        (player.tileX + player.dir.dy * 2).coerceIn(1, maze.width - 2),
                        (player.tileY + player.dir.dx * 2).coerceIn(1, maze.height - 2)
                    ).takeIf { maze.isWalkable(it.x, it.y) } ?: GridPos(player.tileX, player.tileY)
                    stepChaseEnemy(enemy, speed * 0.94f, dt, flank)
                }
            }
            EnemyAiPhase.TELEGRAPH -> {
                enemy.phaseTimer -= dt
                if (enemy.phaseTimer <= 0f) {
                    enemy.x = enemy.telegraphTargetX
                    enemy.y = enemy.telegraphTargetY
                    enemy.tileX = enemy.x.roundToInt().coerceIn(0, maze.width - 1)
                    enemy.tileY = enemy.y.roundToInt().coerceIn(0, maze.height - 1)
                    enemy.phase = EnemyAiPhase.ACTION
                    enemy.phaseTimer = 0.56f
                    enemy.pulseRadius = 0.3f
                }
            }
            EnemyAiPhase.ACTION -> {
                enemy.phaseTimer -= dt
                enemy.pulseRadius += dt * 4.0f
                val distToPlayer = hypot(enemy.x - player.x, enemy.y - player.y)
                if (abs(distToPlayer - enemy.pulseRadius) < 0.36f && enemy.pulseRadius > 0.5f) {
                    handleIncomingAttack(enemy, "WRAITH PULSE")
                }
                if (enemy.phaseTimer <= 0f) {
                    enemy.phase = EnemyAiPhase.ACTIVE
                    enemy.pulseRadius = 0f
                    enemy.actionCooldown = (4.0f - stageNumber * 0.15f).coerceAtLeast(2.6f)
                }
            }
            else -> {}
        }
    }

    private fun updateSentinel(enemy: EnemyState, speed: Float, dt: Float) {
        when (enemy.phase) {
            EnemyAiPhase.ACTIVE -> {
                val losDir = lineOfSightDirection(enemy.tileX, enemy.tileY, player.tileX, player.tileY)
                if (losDir != null && enemy.actionCooldown <= 0f && player.emberTimer <= 0f && requestDirectorSlot(0.7f)) {
                    enemy.dir = losDir
                    enemy.chargeDir = losDir
                    enemy.phase = EnemyAiPhase.TELEGRAPH
                    enemy.phaseTimer = (0.62f - stageNumber * 0.02f).coerceAtLeast(0.45f)
                    emit(GameEvent.ENEMY_TELEGRAPH)
                } else {
                    // Actively patrol toward player's current section if far away
                    val dist = hypot(enemy.x - player.x, enemy.y - player.y)
                    if (dist > 9f) {
                        stepChaseEnemy(enemy, speed, dt, GridPos(player.tileX, player.tileY))
                    } else {
                        stepPatrolEnemy(enemy, speed, dt)
                    }
                }
            }
            EnemyAiPhase.TELEGRAPH -> {
                enemy.phaseTimer -= dt
                if (enemy.phaseTimer <= 0f) {
                    fireProjectile(enemy, enemy.chargeDir, speed = 6.8f, isViolet = false)
                    enemy.phase = EnemyAiPhase.ACTIVE
                    enemy.actionCooldown = (2.3f - stageNumber * 0.08f).coerceAtLeast(1.45f)
                }
            }
            else -> {}
        }
    }

    private fun updateReaper(enemy: EnemyState, speed: Float, dt: Float) {
        enemy.enraged = enemy.hp <= 1 || player.hp <= 1 || stageNumber >= 5
        val lookAhead = if (enemy.enraged) 4 else 3
        val predictedX = (player.tileX + player.dir.dx * lookAhead).coerceIn(1, maze.width - 2)
        val predictedY = (player.tileY + player.dir.dy * lookAhead).coerceIn(1, maze.height - 2)
        val target = if (maze.isWalkable(predictedX, predictedY)) {
            GridPos(predictedX, predictedY)
        } else {
            GridPos(player.tileX, player.tileY)
        }

        when (enemy.phase) {
            EnemyAiPhase.ACTIVE -> {
                val dist = hypot(enemy.x - player.x, enemy.y - player.y)
                if (dist < 2.2f && enemy.actionCooldown <= 0f && player.emberTimer <= 0f && requestDirectorSlot(0.65f)) {
                    enemy.phase = EnemyAiPhase.TELEGRAPH
                    enemy.phaseTimer = if (enemy.enraged) 0.34f else 0.45f
                    enemy.chargeDir = pickDirectionToward(enemy.tileX, enemy.tileY, player.tileX, player.tileY)
                    emit(GameEvent.ENEMY_TELEGRAPH)
                } else {
                    stepChaseEnemy(enemy, speed, dt, target)
                }
            }
            EnemyAiPhase.TELEGRAPH -> {
                enemy.phaseTimer -= dt
                if (enemy.phaseTimer <= 0f) {
                    enemy.phase = EnemyAiPhase.ACTION
                    enemy.phaseTimer = 0.26f
                }
            }
            EnemyAiPhase.ACTION -> {
                enemy.phaseTimer -= dt
                moveEntityAlongDirection(enemy.x, enemy.y, enemy.chargeDir, speed * 2.25f * dt) { nx, ny, blocked ->
                    enemy.x = nx
                    enemy.y = ny
                    enemy.tileX = nx.roundToInt().coerceIn(0, maze.width - 1)
                    enemy.tileY = ny.roundToInt().coerceIn(0, maze.height - 1)
                    if (blocked) enemy.phaseTimer = 0f
                }
                if (enemy.phaseTimer <= 0f) {
                    enemy.phase = EnemyAiPhase.ACTIVE
                    enemy.actionCooldown = if (enemy.enraged) 1.15f else 1.95f
                }
            }
            else -> {}
        }
    }

    private fun updateWatcher(enemy: EnemyState, speed: Float, dt: Float) {
        when (enemy.phase) {
            EnemyAiPhase.ACTIVE -> {
                val losDir = lineOfSightDirection(enemy.tileX, enemy.tileY, player.tileX, player.tileY)
                val dist = hypot(enemy.x - player.x, enemy.y - player.y)
                if (losDir != null && enemy.actionCooldown <= 0f && requestDirectorSlot(0.75f)) {
                    enemy.dir = losDir
                    enemy.chargeDir = losDir
                    enemy.phase = EnemyAiPhase.TELEGRAPH
                    enemy.phaseTimer = (0.54f - stageNumber * 0.02f).coerceAtLeast(0.38f)
                    emit(GameEvent.ENEMY_TELEGRAPH)
                } else if (dist < 3.4f) {
                    // Pressure exit lanes by backing smoothly toward an adjacent open corridor
                    val escapeCut = GridPos(
                        (player.tileX + player.dir.dx * 4).coerceIn(1, maze.width - 2),
                        (player.tileY + player.dir.dy * 4).coerceIn(1, maze.height - 2)
                    )
                    stepChaseEnemy(enemy, speed, dt, escapeCut, flee = true)
                } else {
                    stepChaseEnemy(enemy, speed * 0.9f, dt, GridPos(player.tileX, player.tileY))
                }
            }
            EnemyAiPhase.TELEGRAPH -> {
                enemy.phaseTimer -= dt
                if (enemy.phaseTimer <= 0f) {
                    fireProjectile(enemy, enemy.chargeDir, speed = 8.8f, isViolet = true)
                    enemy.phase = EnemyAiPhase.ACTIVE
                    enemy.actionCooldown = (2.1f - stageNumber * 0.07f).coerceAtLeast(1.4f)
                }
            }
            else -> {}
        }
    }

    private fun updateExecutioner(enemy: EnemyState, speed: Float, dt: Float) {
        when (enemy.phase) {
            EnemyAiPhase.ACTIVE -> {
                val losDir = lineOfSightDirection(enemy.tileX, enemy.tileY, player.tileX, player.tileY)
                if (losDir != null && enemy.actionCooldown <= 0f && requestDirectorSlot(1.0f)) {
                    enemy.dir = losDir
                    enemy.chargeDir = losDir
                    enemy.phase = EnemyAiPhase.TELEGRAPH
                    enemy.phaseTimer = (0.82f - stageNumber * 0.025f).coerceAtLeast(0.62f)
                    var cx = enemy.tileX
                    var cy = enemy.tileY
                    var steps = 0
                    while (steps < 18 && maze.isWalkable(cx + losDir.dx, cy + losDir.dy)) {
                        cx += losDir.dx
                        cy += losDir.dy
                        steps++
                    }
                    enemy.telegraphTargetX = cx.toFloat()
                    enemy.telegraphTargetY = cy.toFloat()
                    emit(GameEvent.ENEMY_TELEGRAPH)
                } else {
                    // Relentlessly close distance to align a long corridor charge
                    stepChaseEnemy(enemy, speed * 0.95f, dt, GridPos(player.tileX, player.tileY))
                }
            }
            EnemyAiPhase.TELEGRAPH -> {
                enemy.phaseTimer -= dt
                if (enemy.phaseTimer <= 0f) {
                    enemy.phase = EnemyAiPhase.ACTION
                    enemy.phaseTimer = 2.0f
                }
            }
            EnemyAiPhase.ACTION -> {
                enemy.phaseTimer -= dt
                moveEntityAlongDirection(enemy.x, enemy.y, enemy.chargeDir, 9.6f * dt) { nx, ny, blocked ->
                    enemy.x = nx
                    enemy.y = ny
                    enemy.tileX = nx.roundToInt().coerceIn(0, maze.width - 1)
                    enemy.tileY = ny.roundToInt().coerceIn(0, maze.height - 1)
                    if (blocked) {
                        enemy.phase = EnemyAiPhase.STUNNED
                        enemy.phaseTimer = 1.45f
                        enemy.actionCooldown = 2.6f
                        triggerShake(0.25f, 7f)
                        addCallout("SLAM!", enemy.x, enemy.y - 0.6f, 0xFF94A3B8, 0.7f)
                    }
                }
            }
            else -> {}
        }
    }

    private fun stepPatrolEnemy(enemy: EnemyState, speed: Float, dt: Float) {
        val cx = enemy.x.roundToInt()
        val cy = enemy.y.roundToInt()
        val nearCenter = hypot(enemy.x - cx, enemy.y - cy) < 0.16f
        val canContinue = canStepFrom(cx, cy, enemy.dir)
        val cooldown = enemyStepCooldowns[enemy.id] ?: -1
        val tileCode = maze.encode(cx, cy)

        if (nearCenter && (!canContinue || (tileCode != cooldown && availableDirections(cx, cy, enemy.dir).size >= 2))) {
            val options = availableDirections(cx, cy, enemy.dir)
            if (options.isNotEmpty()) {
                val pick = options[(cx * 7 + cy * 13 + elapsedTime.toInt() + enemy.id) % options.size]
                enemy.dir = pick
                enemy.x = cx.toFloat()
                enemy.y = cy.toFloat()
            } else if (canStepFrom(cx, cy, enemy.dir.opposite())) {
                enemy.dir = enemy.dir.opposite()
            }
            enemyStepCooldowns[enemy.id] = tileCode
        }

        moveEntityAlongDirection(enemy.x, enemy.y, enemy.dir, speed * dt) { nx, ny, blocked ->
            enemy.x = nx
            enemy.y = ny
            enemy.tileX = nx.roundToInt().coerceIn(0, maze.width - 1)
            enemy.tileY = ny.roundToInt().coerceIn(0, maze.height - 1)
            if (blocked) enemy.dir = enemy.dir.opposite()
        }
    }

    private fun stepChaseEnemy(
        enemy: EnemyState,
        speed: Float,
        dt: Float,
        target: GridPos,
        flee: Boolean = false
    ) {
        val cx = enemy.x.roundToInt()
        val cy = enemy.y.roundToInt()
        val nearCenter = hypot(enemy.x - cx, enemy.y - cy) < 0.16f
        val tileCode = maze.encode(cx, cy)
        val lastTile = enemyStepCooldowns[enemy.id] ?: -1

        if (nearCenter && (tileCode != lastTile || !canStepFrom(cx, cy, enemy.dir))) {
            val nextDir = if (flee) {
                pickFleeDirection(cx, cy, enemy.dir)
            } else {
                pickDirectionToward(cx, cy, target.x, target.y, preferNotReverse = enemy.dir.opposite())
            }
            if (nextDir != enemy.dir) {
                enemy.x = cx.toFloat()
                enemy.y = cy.toFloat()
            }
            enemy.dir = nextDir
            enemyStepCooldowns[enemy.id] = tileCode
        }

        moveEntityAlongDirection(enemy.x, enemy.y, enemy.dir, speed * dt) { nx, ny, blocked ->
            enemy.x = nx
            enemy.y = ny
            enemy.tileX = nx.roundToInt().coerceIn(0, maze.width - 1)
            enemy.tileY = ny.roundToInt().coerceIn(0, maze.height - 1)
            if (blocked) {
                enemy.dir = availableDirections(enemy.tileX, enemy.tileY, enemy.dir)
                    .firstOrNull() ?: enemy.dir.opposite()
            }
        }
    }

    private fun availableDirections(tx: Int, ty: Int, current: Direction): List<Direction> {
        val opp = current.opposite()
        return Direction.entries.filter { it != opp && canStepFrom(tx, ty, it) }
    }

    private fun pickFleeDirection(tx: Int, ty: Int, current: Direction): Direction {
        val options = Direction.entries.filter { canStepFrom(tx, ty, it) }
        if (options.isEmpty()) return current
        return options.maxByOrNull { dir ->
            hypot((tx + dir.dx - player.tileX).toFloat(), (ty + dir.dy - player.tileY).toFloat())
        } ?: current
    }

    private fun pickDirectionToward(
        sx: Int,
        sy: Int,
        tx: Int,
        ty: Int,
        preferNotReverse: Direction? = null
    ): Direction {
        if (sx == tx && sy == ty) return Direction.entries.firstOrNull { canStepFrom(sx, sy, it) } ?: Direction.LEFT

        val visited = BooleanArray(maze.width * maze.height)
        val firstStep = arrayOfNulls<Direction>(maze.width * maze.height)
        val queue = ArrayDeque<GridPos>()
        val startCode = maze.encode(sx, sy)
        visited[startCode] = true

        val initialDirs = Direction.entries.sortedBy { if (it == preferNotReverse) 1 else 0 }
        for (d in initialDirs) {
            val rawX = sx + d.dx
            val ny = sy + d.dy
            if (!maze.isWalkable(rawX, ny)) continue
            val nx = maze.wrapX(rawX, ny)
            val code = maze.encode(nx, ny)
            if (nx == tx && ny == ty) return d
            if (!visited[code]) {
                visited[code] = true
                firstStep[code] = d
                queue.add(GridPos(nx, ny))
            }
        }

        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            val curDir = firstStep[maze.encode(cur.x, cur.y)] ?: continue
            for (d in Direction.entries) {
                val rawX = cur.x + d.dx
                val ny = cur.y + d.dy
                if (!maze.isWalkable(rawX, ny)) continue
                val nx = maze.wrapX(rawX, ny)
                val code = maze.encode(nx, ny)
                if (nx == tx && ny == ty) return curDir
                if (!visited[code]) {
                    visited[code] = true
                    firstStep[code] = curDir
                    queue.add(GridPos(nx, ny))
                }
            }
        }

        return Direction.entries.firstOrNull { canStepFrom(sx, sy, it) } ?: Direction.LEFT
    }

    private fun lineOfSightDirection(sx: Int, sy: Int, tx: Int, ty: Int): Direction? {
        if (sx == tx && sy != ty) {
            val step = (ty - sy).sign
            var y = sy + step
            while (y != ty) {
                if (!maze.isWalkable(sx, y)) return null
                y += step
            }
            return if (step > 0) Direction.DOWN else Direction.UP
        }
        if (sy == ty && sx != tx) {
            val step = (tx - sx).sign
            var x = sx + step
            while (x != tx) {
                if (!maze.isWalkable(x, sy)) return null
                x += step
            }
            return if (step > 0) Direction.RIGHT else Direction.LEFT
        }
        return null
    }

    private fun findAmbushTeleportTile(): GridPos {
        val candidates = mutableListOf<GridPos>()
        // Bias teleportation slightly ahead of player's corridor heading
        val anchorX = (player.tileX + player.dir.dx * 2).coerceIn(2, maze.width - 3)
        val anchorY = (player.tileY + player.dir.dy * 2).coerceIn(2, maze.height - 3)
        for (dy in -3..3) {
            for (dx in -3..3) {
                val dist = abs(dx) + abs(dy)
                if (dist !in 2..3) continue
                val nx = anchorX + dx
                val ny = anchorY + dy
                val distFromPlayer = abs(nx - player.tileX) + abs(ny - player.tileY)
                if (distFromPlayer >= 2 && nx in 1 until maze.width - 1 && ny in 1 until maze.height - 1 && maze.isWalkable(nx, ny)) {
                    candidates.add(GridPos(nx, ny))
                }
            }
        }
        return if (candidates.isEmpty()) {
            GridPos(maze.width / 2, maze.height / 2)
        } else {
            candidates[(elapsedTime * 11f).toInt().mod(candidates.size)]
        }
    }

    private fun fireProjectile(enemy: EnemyState, dir: Direction, speed: Float, isViolet: Boolean) {
        projectiles.add(
            ProjectileState(
                id = nextProjectileId++,
                x = enemy.x + dir.dx * 0.45f,
                y = enemy.y + dir.dy * 0.45f,
                vx = dir.dx * speed,
                vy = dir.dy * speed,
                isViolet = isViolet,
                reflected = false,
                sourceEnemyId = enemy.id
            )
        )
    }

    private fun updateProjectiles(dt: Float) {
        val iterator = projectiles.iterator()
        while (iterator.hasNext()) {
            val p = iterator.next()
            p.x += p.vx * dt
            p.y += p.vy * dt

            val tx = p.x.roundToInt()
            val ty = p.y.roundToInt()
            if (tx !in 0 until maze.width || ty !in 0 until maze.height || !maze.isWalkable(tx, ty)) {
                iterator.remove()
                continue
            }

            if (p.reflected) {
                val hitEnemy = enemies.firstOrNull {
                    it.phase != EnemyAiPhase.BANISHED && hypot(it.x - p.x, it.y - p.y) < 0.65f
                }
                if (hitEnemy != null) {
                    hitEnemy.hp -= 2
                    hitEnemy.phase = EnemyAiPhase.STUNNED
                    hitEnemy.phaseTimer = 2.4f
                    addCallout("STUNNED!", hitEnemy.x, hitEnemy.y - 0.6f, 0xFF22D3EE, 0.9f)
                    if (hitEnemy.hp <= 0) {
                        banishEnemy(hitEnemy, fromPowerPellet = false)
                    }
                    iterator.remove()
                }
            } else {
                val distPlayer = hypot(player.x - p.x, player.y - p.y)
                if (distPlayer < 0.55f) {
                    if (player.emberTimer > 0f) {
                        // Power pellet invincibility harmlessly shatters incoming projectiles
                        addCallout("SHIELD!", player.x, player.y - 0.6f, 0xFFF5C542, 0.5f)
                        iterator.remove()
                    } else if (player.parryTimer > 0f) {
                        p.vx = -p.vx * 1.25f
                        p.vy = -p.vy * 1.25f
                        p.reflected = true
                        val isPerfect = isPerfectParryActive()
                        val reward = applySoulMultiplier(if (isPerfect) 55 else 30)
                        carriedSouls += reward
                        score += reward * 2
                        if (isPerfect) {
                            player.stamina = (player.stamina + 35f).coerceAtMost(player.maxStamina)
                            emit(GameEvent.PERFECT_PARRY)
                            addCallout("PERFECT!", player.x, player.y - 0.7f, 0xFFF5C542, 0.9f)
                            flashScreen(0xFFF5C542, 0.25f)
                        } else {
                            emit(GameEvent.PROJECTILE_REFLECTED)
                            addCallout("REFLECT!", player.x, player.y - 0.7f, 0xFF38BDF8, 0.8f)
                        }
                        hitstopTimer = 0.06f
                        triggerShake(0.14f, 4f)
                    } else if (player.invulnTimer <= 0f) {
                        damagePlayer(1)
                        iterator.remove()
                    }
                }
            }
        }
    }

    private fun checkPlayerEnemyContact(enemy: EnemyState) {
        if (enemy.phase == EnemyAiPhase.BANISHED) return
        val dist = hypot(enemy.x - player.x, enemy.y - player.y)
        if (dist > 0.64f) return

        // Defeat frightened or stunned enemies immediately on contact
        if (enemy.phase == EnemyAiPhase.FRIGHTENED || enemy.phase == EnemyAiPhase.STUNNED) {
            banishEnemy(enemy, fromPowerPellet = enemy.phase == EnemyAiPhase.FRIGHTENED)
            return
        }

        // Power Pellet grants true invincibility even against resistant elites
        if (player.emberTimer > 0f) {
            if (enemy.type.powerResistant) {
                enemy.phase = EnemyAiPhase.STUNNED
                enemy.phaseTimer = 1.4f
                addCallout("RESIST! STUNNED", enemy.x, enemy.y - 0.65f, 0xFFF59E0B, 0.9f)
                hitstopTimer = 0.05f
            } else {
                banishEnemy(enemy, fromPowerPellet = true)
            }
            return
        }

        if (player.parryTimer > 0f) {
            val isPerfect = isPerfectParryActive()
            enemy.phase = EnemyAiPhase.STUNNED
            enemy.phaseTimer = if (isPerfect) 2.2f else 1.3f
            val reward = applySoulMultiplier(if (isPerfect) 65 else 35)
            carriedSouls += reward
            score += reward * 2
            player.invulnTimer = 0.45f
            if (isPerfect) {
                player.stamina = (player.stamina + 40f).coerceAtMost(player.maxStamina)
                emit(GameEvent.PERFECT_PARRY)
                addCallout("PERFECT PARRY!", player.x, player.y - 0.75f, 0xFFF5C542, 1.0f)
                flashScreen(0xFFF5C542, 0.28f)
            } else {
                emit(GameEvent.PARRY_SUCCESS)
                addCallout("PARRY!", player.x, player.y - 0.7f, 0xFF38BDF8, 0.85f)
            }
            hitstopTimer = 0.075f
            triggerShake(0.18f, 5.5f)
            return
        }

        handleIncomingAttack(enemy, enemy.type.displayName)
    }

    private fun handleIncomingAttack(enemy: EnemyState, label: String) {
        if (player.invulnTimer > 0f || player.emberTimer > 0f) return
        if (player.parryTimer > 0f) {
            val isPerfect = isPerfectParryActive()
            enemy.phase = EnemyAiPhase.STUNNED
            enemy.phaseTimer = if (isPerfect) 2.0f else 1.2f
            val reward = applySoulMultiplier(if (isPerfect) 60 else 30)
            carriedSouls += reward
            score += reward * 2
            emit(if (isPerfect) GameEvent.PERFECT_PARRY else GameEvent.PARRY_SUCCESS)
            addCallout(if (isPerfect) "PERFECT!" else "PARRY!", player.x, player.y - 0.7f, 0xFFF5C542, 0.8f)
            hitstopTimer = 0.06f
            return
        }
        damagePlayer(enemy.type.contactDamage, label)
    }

    private fun isPerfectParryActive(): Boolean {
        val elapsedInWindow = player.parryWindowDuration - player.parryTimer
        return elapsedInWindow <= computePerfectParryWindow()
    }

    private fun banishEnemy(enemy: EnemyState, fromPowerPellet: Boolean) {
        enemy.phase = EnemyAiPhase.BANISHED
        enemy.respawnTimer = 7.5f
        val baseReward = if (fromPowerPellet) {
            powerPelletCombo = (powerPelletCombo + 1).coerceAtMost(4)
            100 * powerPelletCombo
        } else {
            enemy.type.soulReward
        }
        val reward = applySoulMultiplier(baseReward)
        carriedSouls += reward
        score += reward * 3
        onEnemyDefeated(enemy.type)
        emit(GameEvent.ENEMY_BANISHED)
        addCallout("+$reward SOULS", enemy.x, enemy.y - 0.65f, 0xFFF5C542, 1.0f)
        hitstopTimer = 0.055f
        triggerShake(0.16f, 4.5f)
    }

    private fun damagePlayer(amount: Int, sourceLabel: String = "") {
        player.hp = (player.hp - amount).coerceAtLeast(0)
        player.invulnTimer = 1.35f
        hitstopTimer = 0.08f
        triggerShake(0.28f, 8f)
        flashScreen(0xFFDC2626, 0.35f)
        emit(GameEvent.PLAYER_HIT)
        addCallout("-$amount HP", player.x, player.y - 0.6f, 0xFFEF4444, 0.9f)

        if (player.hp <= 0) {
            handlePlayerDeath()
        }
    }

    private fun handlePlayerDeath() {
        phase = GamePhase.DEAD
        heldDirections.clear()
        val hasPersistence = RelicId.RING_OF_PERSISTENCE in equippedRelics
        val saved = if (hasPersistence) carriedSouls / 2 else 0
        val lost = carriedSouls - saved
        lastDeathSoulsSaved = saved
        lastDeathSoulsLost = lost
        carriedSouls = 0
        player.emberTimer = 0f
        emit(GameEvent.PLAYER_DEAD)
        onRunEnded(saved, bestStageSeen, score)
    }

    private fun checkStageCompletion() {
        if (activeDots.isEmpty() && activeEmbers.isEmpty() && phase == GamePhase.PLAYING) {
            phase = GamePhase.STAGE_CLEAR
            heldDirections.clear()
            emit(GameEvent.STAGE_CLEAR)
            flashScreen(0xFF38BDF8, 0.3f)
        }
    }

    private fun triggerShake(duration: Float, intensity: Float) {
        shakeTimer = maxOf(shakeTimer, duration)
        shakeIntensity = maxOf(shakeIntensity, intensity)
    }

    private fun flashScreen(colorArgb: Long, alpha: Float) {
        screenFlashColorArgb = colorArgb
        screenFlashAlpha = maxOf(screenFlashAlpha, alpha)
    }

    private fun addCallout(text: String, x: Float, y: Float, colorArgb: Long, duration: Float) {
        if (callouts.size > 12) callouts.removeAt(0)
        callouts.add(FloatingCallout(text, x, y, colorArgb, duration, duration))
    }

    private fun updateCallouts(dt: Float) {
        val it = callouts.iterator()
        while (it.hasNext()) {
            val c = it.next()
            c.life -= dt
            if (c.life <= 0f) it.remove()
        }
    }

    private fun emit(event: GameEvent) {
        if (pendingEvents.size < 32) pendingEvents.addLast(event)
    }
}
