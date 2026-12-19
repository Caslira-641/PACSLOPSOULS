package com.example.game

enum class Direction(val dx: Int, val dy: Int) {
    UP(0, -1),
    DOWN(0, 1),
    LEFT(-1, 0),
    RIGHT(1, 0);

    fun opposite(): Direction = when (this) {
        UP -> DOWN
        DOWN -> UP
        LEFT -> RIGHT
        RIGHT -> LEFT
    }
}

enum class TileType {
    WALL,
    CORRIDOR,
    TUNNEL
}

enum class EnemyType(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val baseSpeed: Float,
    val soulReward: Int,
    val maxHp: Int,
    val contactDamage: Int,
    val powerResistant: Boolean = false
) {
    HUNTER(
        id = "hunter",
        displayName = "HUNTER",
        subtitle = "Crimson Horned Stalker",
        baseSpeed = 3.0f,
        soulReward = 80,
        maxHp = 2,
        contactDamage = 1
    ),
    WRAITH(
        id = "wraith",
        displayName = "WRAITH",
        subtitle = "Astral Void Phantom",
        baseSpeed = 2.45f,
        soulReward = 110,
        maxHp = 2,
        contactDamage = 1
    ),
    SENTINEL(
        id = "sentinel",
        displayName = "SENTINEL",
        subtitle = "Iron Corridor Warden",
        baseSpeed = 2.35f,
        soulReward = 100,
        maxHp = 2,
        contactDamage = 1
    ),
    REAPER(
        id = "reaper",
        displayName = "REAPER",
        subtitle = "Scythe of Foresight",
        baseSpeed = 3.15f,
        soulReward = 135,
        maxHp = 3,
        contactDamage = 1
    ),
    WATCHER(
        id = "watcher",
        displayName = "WATCHER",
        subtitle = "Amber Astral Eye",
        baseSpeed = 2.25f,
        soulReward = 120,
        maxHp = 2,
        contactDamage = 1,
        powerResistant = true
    ),
    EXECUTIONER(
        id = "executioner",
        displayName = "EXECUTIONER",
        subtitle = "Iron Rampart Juggernaut",
        baseSpeed = 2.1f,
        soulReward = 160,
        maxHp = 3,
        contactDamage = 1,
        powerResistant = true
    )
}

enum class RelicId(
    val key: String,
    val displayName: String,
    val shortEffect: String,
    val description: String,
    val cost: Int
) {
    RING_OF_PERSISTENCE(
        key = "ring_of_persistence",
        displayName = "Ring of Persistence",
        shortEffect = "Keep 50% carried souls on death",
        description = "Forged from stubborn ash. Half of your unbanked souls survive when you fall.",
        cost = 200
    ),
    EMBER_CRYSTAL(
        key = "ember_crystal",
        displayName = "Ember Crystal",
        shortEffect = "+50% Power Pellet duration",
        description = "A trapped coal that refuses to dim. Extends Power Pellet invincibility from 8s to 12s.",
        cost = 250
    ),
    BROKEN_AEGIS(
        key = "broken_aegis",
        displayName = "Broken Aegis",
        shortEffect = "+60% perfect parry window",
        description = "A fractured buckler humming with muscle memory. Widens parry & perfect-parry timing.",
        cost = 300
    ),
    HEART_OF_ASH(
        key = "heart_of_ash",
        displayName = "Heart of Ash",
        shortEffect = "+1 Max Health (up to 5)",
        description = "Pulsing cinders knit into your ribs. Begins every run with +1 maximum vitality.",
        cost = 350
    ),
    WINDRUNNERS_CHARM(
        key = "windrunners_charm",
        displayName = "Windrunner's Charm",
        shortEffect = "-40% dodge stamina cost",
        description = "Whisper-light talisman carved from gale stone. Allows more frequent evasive dashes.",
        cost = 260
    ),
    SOUL_HARVESTER(
        key = "soul_harvester",
        displayName = "Soul Harvester",
        shortEffect = "+35% souls earned",
        description = "A silver sickle charm that draws stray wisps from every orb and banished fiend.",
        cost = 320
    );

    companion object {
        fun fromKey(key: String): RelicId? = entries.firstOrNull { it.key == key }
    }
}

enum class GamePhase {
    PLAYING,
    PAUSED,
    STAGE_CLEAR,
    DEAD
}

enum class GameEvent {
    DOT_COLLECTED,
    EMBER_COLLECTED,
    DODGE,
    PARRY_ATTEMPT,
    PARRY_SUCCESS,
    PERFECT_PARRY,
    ESTUS_DRINK,
    PLAYER_HIT,
    ENEMY_TELEGRAPH,
    ENEMY_BANISHED,
    PROJECTILE_REFLECTED,
    STAGE_CLEAR,
    PLAYER_DEAD,
    LEVEL_RETRY
}

data class GridPos(val x: Int, val y: Int)

data class PlayerState(
    var x: Float,
    var y: Float,
    var tileX: Int,
    var tileY: Int,
    var dir: Direction = Direction.RIGHT,
    var bufferedDir: Direction? = null,
    var moving: Boolean = false,
    var hp: Int = 3,
    var maxHp: Int = 3,
    var estus: Int = 3,
    var maxEstus: Int = 3,
    var stamina: Float = 100f,
    var maxStamina: Float = 100f,
    var dodgeTimer: Float = 0f,
    var dodgeCooldown: Float = 0f,
    var dodgeDir: Direction = Direction.RIGHT,
    var parryTimer: Float = 0f,
    var parryCooldown: Float = 0f,
    var parryWindowDuration: Float = 0.28f,
    var invulnTimer: Float = 0f,
    var estusFlashTimer: Float = 0f,
    var mouthPhase: Float = 0f,
    var emberTimer: Float = 0f,
    var emberMaxDuration: Float = 8.0f
)

enum class EnemyAiPhase {
    ACTIVE,
    TELEGRAPH,
    ACTION,
    FRIGHTENED,
    STUNNED,
    BANISHED
}

data class EnemyState(
    val id: Int,
    val type: EnemyType,
    val spawnX: Int,
    val spawnY: Int,
    var x: Float,
    var y: Float,
    var tileX: Int,
    var tileY: Int,
    var dir: Direction = Direction.LEFT,
    var hp: Int = type.maxHp,
    var maxHp: Int = type.maxHp,
    var phase: EnemyAiPhase = EnemyAiPhase.ACTIVE,
    var phaseTimer: Float = 0f,
    var actionCooldown: Float = 1.6f,
    var respawnTimer: Float = 0f,
    var telegraphTargetX: Float = 0f,
    var telegraphTargetY: Float = 0f,
    var chargeDir: Direction = Direction.LEFT,
    var pulseRadius: Float = 0f,
    var enraged: Boolean = false,
    var animPhase: Float = 0f,
    var lastTileCode: Int = -1,
    var stuckTimer: Float = 0f,
    var resistedPowerWarning: Boolean = false
)

data class ProjectileState(
    val id: Int,
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val isViolet: Boolean,
    var reflected: Boolean = false,
    val sourceEnemyId: Int
)

data class FloatingCallout(
    val text: String,
    val x: Float,
    val y: Float,
    val colorArgb: Long,
    var life: Float,
    val maxLife: Float
)

data class SavedRunSnapshot(
    val stageNumber: Int,
    val carriedSouls: Int,
    val score: Int,
    val hp: Int,
    val maxHp: Int,
    val estus: Int,
    val collectedDots: Set<Int>
)

data class GameSettings(
    val soundEnabled: Boolean = true,
    val crtEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val swapControls: Boolean = false,
    val devToolsEnabled: Boolean = false,
    val masterVolume: Float = 0.85f,
    val musicVolume: Float = 0.50f,
    val sfxVolume: Float = 0.85f,
    val collectibleVolume: Float = 0.75f
)

data class PersistentProgress(
    val bankedSouls: Int = 0,
    val ownedRelics: Set<String> = emptySet(),
    val equippedRelicSlot1: String? = null,
    val equippedRelicSlot2: String? = null,
    val bestStage: Int = 1,
    val bestScore: Int = 0,
    val discoveredEnemies: Set<String> = emptySet(),
    val enemyEncounters: Map<String, Int> = emptyMap(),
    val enemyDefeats: Map<String, Int> = emptyMap(),
    val savedRun: SavedRunSnapshot? = null,
    val settings: GameSettings = GameSettings()
) {
    fun equippedRelics(): Set<RelicId> = buildSet {
        equippedRelicSlot1?.let { RelicId.fromKey(it)?.let(::add) }
        equippedRelicSlot2?.let { RelicId.fromKey(it)?.let(::add) }
    }
}

data class HudSnapshot(
    val phase: GamePhase = GamePhase.PLAYING,
    val stageNumber: Int = 1,
    val stageName: String = "Forgotten Crypt",
    val sectionName: String = "Main Chamber",
    val sectionIndex: Int = 0,
    val sectionBannerText: String? = null,
    val cycleNumber: Int = 1,
    val nextStageName: String = "Labyrinth",
    val hp: Int = 3,
    val maxHp: Int = 3,
    val estus: Int = 3,
    val maxEstus: Int = 3,
    val stamina: Float = 100f,
    val maxStamina: Float = 100f,
    val carriedSouls: Int = 0,
    val score: Int = 0,
    val dotsRemaining: Int = 0,
    val dotsTotal: Int = 0,
    val powerPelletsRemaining: Int = 2,
    val emberRemaining: Float = 0f,
    val emberMaxDuration: Float = 8.0f,
    val lastDeathSoulsSaved: Int = 0,
    val lastDeathSoulsLost: Int = 0,
    val dodgeCooldownFrac: Float = 0f,
    val parryCooldownFrac: Float = 0f,
    val canDodge: Boolean = true,
    val canParry: Boolean = true,
    val transitionAlpha: Float = 0f
)
