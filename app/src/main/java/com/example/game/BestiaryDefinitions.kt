package com.example.game

data class BestiaryEntry(
    val type: EnemyType,
    val attackWarning: String,
    val behaviorNotes: String,
    val lore: String,
    val primaryColorHex: Long,
    val accentColorHex: Long,
    val counterTip: String
)

object BestiaryDefinitions {
    val entries: List<BestiaryEntry> = listOf(
        BestiaryEntry(
            type = EnemyType.HUNTER,
            attackWarning = "Crimson horn flare & brief lunge crouch.",
            behaviorNotes = "Uses maze pathfinding to relentlessly pursue your position through corridors.",
            lore = "Former hounds of the sunken king, warped by crimson ichor to hunt warm souls endlessly.",
            primaryColorHex = 0xFFDC2626,
            accentColorHex = 0xFFFCA5A5,
            counterTip = "Parry the lunge spark for bonus souls, or break line of sight around pillars."
        ),
        BestiaryEntry(
            type = EnemyType.WRAITH,
            attackWarning = "Pulsing violet rune ring marks its teleport arrival.",
            behaviorNotes = "Phases directly near you across walls, then unleashes an expanding astral shockwave.",
            lore = "Echoes of drowned scholars that drift between cracks in the crypt stone.",
            primaryColorHex = 0xFF8B5CF6,
            accentColorHex = 0xFFE9D5FF,
            counterTip = "Step out of the violet ring or time a Dodge through the expanding pulse."
        ),
        BestiaryEntry(
            type = EnemyType.SENTINEL,
            attackWarning = "Cyan visor charges brightly before firing a red bolt.",
            behaviorNotes = "Patrols long straightaways and fires crimson bolts on sight. Stunned if hit by its own reflected shot.",
            lore = "Automata forged in blue-steel plate to guard the forgotten vaults until rust claims them.",
            primaryColorHex = 0xFF64748B,
            accentColorHex = 0xFF22D3EE,
            counterTip = "Parry the red bolt to reflect it straight back and stun the Sentinel."
        ),
        BestiaryEntry(
            type = EnemyType.REAPER,
            attackWarning = "Dark crimson hood glows as its scythe flashes forward.",
            behaviorNotes = "Predicts your movement 3 tiles ahead to cut off escapes. Grows faster and deadlier at low HP.",
            lore = "Silent executioners of the lower catacombs who strike where prey intend to flee.",
            primaryColorHex = 0xFF991B1B,
            accentColorHex = 0xFFF5C542,
            counterTip = "Feint down a corridor then reverse direction to fool its ambush prediction."
        ),
        BestiaryEntry(
            type = EnemyType.WATCHER,
            attackWarning = "Amber iris snaps wide with a violet halo.",
            behaviorNotes = "Hovers strategically at mid-range and fires swift violet bolts down open lanes.",
            lore = "Severed eyes of the abyssal observatory, forever measuring the flicker of passing souls.",
            primaryColorHex = 0xFFF59E0B,
            accentColorHex = 0xFFA855F7,
            counterTip = "Dodge perpendicular to its line of sight or reflect the fast violet orb."
        ),
        BestiaryEntry(
            type = EnemyType.EXECUTIONER,
            attackWarning = "Red hazard corridor stripe & heavy stomp before charge.",
            behaviorNotes = "Locks onto aligned corridors and barrels relentlessly until slamming into solid stone.",
            lore = "Iron-clad giants sealed inside the fortress keep; they stop for neither gate nor plea.",
            primaryColorHex = 0xFF475569,
            accentColorHex = 0xFFEF4444,
            counterTip = "Dodge sideways as the red lane flashes — it stuns itself slamming the wall."
        )
    )

    fun byType(type: EnemyType): BestiaryEntry = entries.first { it.type == type }
}
