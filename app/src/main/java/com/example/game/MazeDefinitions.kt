package com.example.game

data class MazeSectionMeta(
    val index: Int,
    val name: String,
    val wallAccentHex: Long,
    val floorBaseHex: Long,
    val floorAltHex: Long
)

data class MazeLayout(
    val index: Int, // 0..5
    val name: String,
    val subtitle: String,
    val sections: List<MazeSectionMeta>,
    val rows: List<String>
) {
    val width: Int get() = rows.first().length
    val height: Int get() = rows.size

    fun charAt(x: Int, y: Int): Char {
        if (y !in rows.indices) return '#'
        val row = rows[y]
        if (x !in row.indices) return '#'
        return row[x]
    }

    fun sectionAtRow(y: Int): MazeSectionMeta {
        return when {
            y <= 10 -> sections[0]
            y <= 20 -> sections[1]
            else -> sections[2]
        }
    }

    fun wallSignature(): String = rows.joinToString("\n") { row ->
        row.map { if (it == '#') '#' else '.' }.joinToString("")
    }
}

data class ParsedMaze(
    val layout: MazeLayout,
    val tiles: Array<Array<TileType>>,
    val playerSpawn: GridPos,
    val enemySpawns: List<Pair<EnemyType, GridPos>>,
    val initialDots: Set<Int>,
    val initialEmbers: Set<Int>, // EXACTLY TWO power pellets per level
    val tunnelRows: Set<Int>
) {
    val width: Int get() = layout.width
    val height: Int get() = layout.height

    fun isWalkable(x: Int, y: Int): Boolean {
        if (y !in 0 until height) return false
        if (x < 0 || x >= width) {
            return tiles[y][0] == TileType.TUNNEL && tiles[y][width - 1] == TileType.TUNNEL
        }
        return tiles[y][x] != TileType.WALL
    }

    fun wrapX(x: Int, y: Int): Int {
        if (y in 0 until height && tiles[y][0] == TileType.TUNNEL && tiles[y][width - 1] == TileType.TUNNEL) {
            return when {
                x < 0 -> width - 1
                x >= width -> 0
                else -> x
            }
        }
        return x.coerceIn(0, width - 1)
    }

    fun sectionIndexAt(y: Int): Int = when {
        y <= 10 -> 0
        y <= 20 -> 1
        else -> 2
    }

    fun encode(x: Int, y: Int): Int = y * width + x
    fun decodeX(code: Int): Int = code % width
    fun decodeY(code: Int): Int = code / width
}

/**
 * Six expansive, genuinely distinct handcrafted 27x31 multi-section dungeon mazes.
 * Each level is partitioned into THREE visually & architecturally distinct sections
 * physically linked by walkable tunnel passages:
 *  - Rows  0..10 : Section A (Main Entry Chamber)
 *  - Rows 10..20 : Section B (Inner Dungeon)   — connected via row 10 tunnel gates
 *  - Rows 20..30 : Section C (Lower Sanctum)   — connected via row 20 tunnel gates
 *
 * EXACTLY TWO Power Pellets ('o') per level, placed strategically in far different sections.
 *
 * Legend:
 *  # = Wall
 *  . = Soul Dot
 *  o = Power Pellet (exactly 2 per level)
 *    = Open corridor / tunnel gate
 *  T = Horizontal warp tunnel (paired on col 0 and col 26)
 *  P = Player spawn
 *  H = Hunter, W = Wraith, S = Sentinel, R = Reaper, A = Watcher, X = Executioner
 */
object MazeDefinitions {
    const val GRID_WIDTH = 27
    const val GRID_HEIGHT = 31
    const val POWER_PELLETS_PER_LEVEL = 2

    val layouts: List<MazeLayout> = listOf(
        // =====================================================================
        // Stage 1: FORGOTTEN CRYPT — Outer Cloister -> Sunken Nave -> Reliquary
        // =====================================================================
        MazeLayout(
            index = 0,
            name = "Forgotten Crypt",
            subtitle = "Cloister • Sunken Nave • Reliquary",
            sections = listOf(
                MazeSectionMeta(0, "Outer Cloister", 0xFF38BDF8, 0xFF070C1B, 0xFF0C1428),
                MazeSectionMeta(1, "Sunken Nave", 0xFF22D3EE, 0xFF06101D, 0xFF0A192B),
                MazeSectionMeta(2, "Reliquary Vault", 0xFFD4AF37, 0xFF100E16, 0xFF171422)
            ),
            rows = listOf(
                "###########################", // 00
                "#o..........#.#..........o#", // 01 — Power Pellet #1? Wait: put #2 in Section C!
                "#.####.#.##.#.#.##.#.####.#", // 02
                "#.#..#.#..#.#.#.#..#.#..#.#", // 03
                "#.#..#.#..#.....#..#.#..#.#", // 04
                "#......####.###.####......#", // 05
                "#.####......# #......####.#", // 06
                "#......####. P .####......#", // 07 — Player spawn Section A
                "#.####.#...     ...#.####.#", // 08
                "#......#.## ### ##.#......#", // 09
                "######.##### # #####.######", // 10 — Tunnel gates (6, 12, 20)
                "#......#...........#......#", // 11 — Section B: Sunken Nave
                "#.####.#.###.#.###.#.####.#", // 12
                "#.#..#...#...H...#...#..#.#", // 13
                "#.#..###.#.#####.#.###..#.#", // 14
                "T........#...S...#........T", // 15 — Side warp tunnel
                "#.#..###.#.#####.#.###..#.#", // 16
                "#.#..#...#... ...#...#..#.#", // 17
                "#.####.#.###.#.###.#.####.#", // 18
                "#......#...........#......#", // 19
                "######.##### # #####.######", // 20 — Tunnel gates (6, 12, 20)
                "#......#...#...#...#......#", // 21 — Section C: Reliquary Vault
                "#.####.###.#.#.#.###.####.#", // 22
                "#.#..#.....#...#.....#..#.#", // 23
                "#.#..#####.#####.#####..#.#", // 24
                "#..........  H  ..........#", // 25
                "#.####.####.#.#.####.####.#", // 26
                "#.#..#.#...#...#...#.#..#.#", // 27
                "#.#..#.#.###.#.###.#.#..#.#", // 28
                "#..........#...#..........#", // 29
                "###########################"  // 30
            ).let { raw ->
                // Move pellet #2 from (25,1) down to (25,29) so the 2 pellets are in Sections A and C!
                raw.mapIndexed { idx, line ->
                    when (idx) {
                        1 -> line.substring(0, 25) + "." + line.substring(26)
                        29 -> line.substring(0, 25) + "o" + line.substring(26)
                        else -> line
                    }
                }
            }
        ),

        // =====================================================================
        // Stage 2: LABYRINTH — Switchback Entry -> Mirror Hall -> Minotaur Core
        // =====================================================================
        MazeLayout(
            index = 1,
            name = "Labyrinth",
            subtitle = "Switchbacks • Mirror Hall • Core",
            sections = listOf(
                MazeSectionMeta(0, "Switchback Entry", 0xFF22D3EE, 0xFF06101B, 0xFF0A1926),
                MazeSectionMeta(1, "Mirror Hall", 0xFF818CF8, 0xFF0B0E22, 0xFF121735),
                MazeSectionMeta(2, "Minotaur Core", 0xFFF59E0B, 0xFF120E14, 0xFF1C141B)
            ),
            rows = listOf(
                "###########################", // 00
                "#.....#.....#.#.....#.....#", // 01
                "#.###.#.###.#.#.###.#.###.#", // 02
                "#o..#...#...#.#...#...#...#", // 03 — Pellet #1 (Section A West)
                "###.###.#.###.###.#.###.###", // 04
                "#.......#... P ...#.......#", // 05 — Player spawn
                "#.#####.###.###.###.#####.#", // 06
                "#.#.....#.........#.....#.#", // 07
                "#.#.###.#.#######.#.###.#.#", // 08
                "#...#...#....H....#...#...#", // 09
                "#####.#####.#.#.#####.#####", // 10 — Tunnel gates (5, 11, 13, 21)
                "#.....#.....#.#.....#.....#", // 11 — Section B: Mirror Hall
                "#.###.#.###.#.#.###.#.###.#", // 12
                "#...#...#...#.#...#...#...#", // 13
                "#.#.#####.#.#.#.#.#####.#.#", // 14
                "#.#...W...#.. ..#...S...#.#", // 15
                "#.#.#####.#.#.#.#.#####.#.#", // 16
                "#...#.....#.#.#.#.....#...#", // 17
                "###.#.#####.#.#.#####.#.###", // 18
                "#...#.......#.#.......#...#", // 19
                "###.#####.###.###.#####.###", // 20 — Tunnel gates (3, 9, 17, 23)
                "#...#.....#.....#.....#...#", // 21 — Section C: Minotaur Core
                "#.#.#.###.#.###.#.###.#.#.#", // 22
                "#.#...#...#.. ..#...#...#.#", // 23
                "#.#####.###.###.###.#####.#", // 24
                "#.......#... H ...#.......#", // 25
                "#.#####.#.###.###.#.#####.#", // 26
                "#.#...#...#.....#...#...#.#", // 27
                "#.#.#.###.#.###.#.###.#.#.#", // 28
                "#...#.....#.....#.....#..o#", // 29 — Pellet #2 (Section C East)
                "###########################"  // 30
            )
        ),

        // =====================================================================
        // Stage 3: CATACOMBS — Ossuary -> Crypt Gallery -> Drowned Tomb
        // =====================================================================
        MazeLayout(
            index = 2,
            name = "Catacombs",
            subtitle = "Ossuary • Crypt Gallery • Tomb",
            sections = listOf(
                MazeSectionMeta(0, "Bone Ossuary", 0xFFA855F7, 0xFF0E091A, 0xFF171029),
                MazeSectionMeta(1, "Crypt Gallery", 0xFF38BDF8, 0xFF08101E, 0xFF0F1B30),
                MazeSectionMeta(2, "Drowned Tomb", 0xFF10B981, 0xFF061313, 0xFF0B1F1E)
            ),
            rows = listOf(
                "###########################", // 00
                "#..#...#...........#...#..#", // 01
                "#..#.#.#.####.####.#.#.#..#", // 02
                "#....#...#... ...#...#....#", // 03
                "####.###.#.##.##.#.###.####", // 04
                "#....#.....# P #.....#....#", // 05 — Player spawn
                "#.####.###.#   #.###.####.#", // 06
                "#.#....#...#   #...#....#.#", // 07
                "#.#.##.#.#.##.##.#.#.##.#.#", // 08
                "#...#..#.#...H...#.#..#...#", // 09
                "###.##.#.####.####.#.##.###", // 10 — Tunnel gates (3, 6, 8, 13, 18, 20, 23)
                "#...#..#.#.......#.#..#...#", // 11 — Section B: Crypt Gallery
                "#.#.##.#.#.##.##.#.#.##.#.#", // 12
                "#.#....#.#.#...#.#.#....#.#", // 13
                "#.####...#.# W #.#...####.#", // 14
                "#......#...#   #...#......#", // 15
                "#.####.###.##.##.###.####.#", // 16
                "#.#..#...#... ...#...#..#.#", // 17
                "#.#..###.###.#.###.###..#.#", // 18
                "#....#...#...R...#...#....#", // 19
                "####.#.###.#####.###.#.####", // 20 — Tunnel gates (4, 6, 10, 16, 20, 22)
                "#o...#...#...#...#...#....#", // 21 — Pellet #1 (Section C West)
                "#.######.###.#.###.######.#", // 22
                "#.#......#...#...#......#.#", // 23
                "#.#.######.##.##.######.#.#", // 24
                "#.#....#...#...#...#....#.#", // 25
                "#.####.#.###.#.###.#.####.#", // 26
                "#.#..#.#...#...#...#.#..#.#", // 27
                "#.#..#.#.#.##.##.#.#.#..#.#", // 28
                "#......#.#... ...#.#.....o#", // 29 — Pellet #2 (Wait: fix to put #1 in Sec A!)
                "###########################"  // 30
            ).let { raw ->
                // Move pellet #1 up to Section A East (25,1) for maximum cross-map travel
                raw.mapIndexed { idx, line ->
                    when (idx) {
                        1 -> line.substring(0, 25) + "o" + line.substring(26)
                        21 -> line.substring(0, 1) + "." + line.substring(2)
                        else -> line
                    }
                }
            }
        ),

        // =====================================================================
        // Stage 4: FORTRESS — Ramparts -> Inner Keep -> Armory Yard
        // =====================================================================
        MazeLayout(
            index = 3,
            name = "Fortress",
            subtitle = "Ramparts • Inner Keep • Armory",
            sections = listOf(
                MazeSectionMeta(0, "Northern Ramparts", 0xFF64748B, 0xFF0A0F1A, 0xFF121B2B),
                MazeSectionMeta(1, "Inner Keep", 0xFFEF4444, 0xFF150A0E, 0xFF211016),
                MazeSectionMeta(2, "Armory Yard", 0xFFF5C542, 0xFF12100B, 0xFF1C1911)
            ),
            rows = listOf(
                "###########################", // 00
                "#o...#.......#.......#....#", // 01 — Pellet #1 (Section A West)
                "#.##.#.#####.#.#####.#.##.#", // 02
                "#.##.#.#...#...#...#.#.##.#", // 03
                "#......#.###.#.###.#......#", // 04
                "######.#.#...P...#.#.######", // 05 — Player spawn
                "#......#.#.##.##.#.#......#", // 06
                "#.######...#...#...######.#", // 07
                "#.#......#.#.S.#.#......#.#", // 08
                "#.#.####.#.#...#.#.####.#.#", // 09
                "#.#.####.###.#.###.####.#.#", // 10 — Tunnel gates (1,3,8,12,18,23,25)
                "#.#......#...#...#......#.#", // 11 — Section B: Inner Keep
                "#.######.#.#####.#.######.#", // 12
                "#........#... ...#........#", // 13
                "####.###.###.#.###.###.####", // 14
                "#....#.#.#...X...#.#.#....#", // 15 — Executioner keep lane!
                "#.##.#.#.#.#####.#.#.#.##.#", // 16
                "#.#..#...#... ...#...#..#.#", // 17
                "#.#.####.###.#.###.####.#.#", // 18
                "#........#...A...#........#", // 19
                "########.###.#.###.########", // 20 — Tunnel gates (8,12,18)
                "#........#...#...#........#", // 21 — Section C: Armory Yard
                "#.######.###.#.###.######.#", // 22
                "#.#....#...#...#...#....#.#", // 23
                "#.#.##.###.##.##.###.##.#.#", // 24
                "#.#..#...#...S...#...#..#.#", // 25
                "#.##.###.###.#.###.###.##.#", // 26
                "#....#...#.......#...#....#", // 27
                "####.#.###.##.##.###.#.####", // 28
                "#..........#...#.........o#", // 29 — Pellet #2 (Section C East)
                "###########################"  // 30
            )
        ),

        // =====================================================================
        // Stage 5: SPIRAL — Outer Ring -> Mid Cloister -> Eye of the Coil
        // =====================================================================
        MazeLayout(
            index = 4,
            name = "Spiral",
            subtitle = "Outer Ring • Cloister • Eye",
            sections = listOf(
                MazeSectionMeta(0, "Outer Ring", 0xFFD4AF37, 0xFF100E16, 0xFF191623),
                MazeSectionMeta(1, "Mid Cloister", 0xFFA855F7, 0xFF0E091A, 0xFF170F29),
                MazeSectionMeta(2, "Eye of the Coil", 0xFF22D3EE, 0xFF06111B, 0xFF0C1D2E)
            ),
            rows = listOf(
                "###########################", // 00
                "#.....#.............#....o#", // 01 — Pellet #1 (Section A East)
                "#.###.#.###########.#.###.#", // 02
                "#.#...#.#.........#.#...#.#", // 03
                "#.#.###.#.###.###.#.###.#.#", // 04
                "#.#...#.#.#..P..#.#.#...#.#", // 05 — Player spawn
                "#.###.#.#.#.#.#.#.#.#.###.#", // 06
                "#.....#.#.#.#.#.#.#.#.....#", // 07
                "#.#####.#.#.#R#.#.#.#####.#", // 08
                "#.......#...# #...#.......#", // 09
                "#.#########.# #.#########.#", // 10 — Tunnel gates (1,11,13,15,25)
                "#.#.......#.#.#.#.......#.#", // 11 — Section B: Mid Cloister
                "#.#.#####.#.#.#.#.#####.#.#", // 12
                "#.#.#...#...#W#...#...#.#.#", // 13
                "#.#.#.#.#####.#####.#.#.#.#", // 14
                "#...#.#.....#.#.....#.#...#", // 15
                "###.#.#####.#.#.#####.#.###", // 16
                "#...#.#...#.#.#.#...#.#...#", // 17
                "#.###.#.#.#.#.#.#.#.#.###.#", // 18
                "#.....#.#...#A#...#.#.....#", // 19
                "#.#####.#####.#####.#####.#", // 20 — Tunnel gates (1,7,13,19,25)
                "#.#.....#...#.#...#.....#.#", // 21 — Section C: Eye of the Coil
                "#.#.###.#.#.#.#.#.#.###.#.#", // 22
                "#.#.#...#.#.#.#.#.#...#.#.#", // 23
                "#...#.###.#..X..#.###.#...#", // 24
                "#...#.#...###.###...#.#...#", // 25
                "#.....#.###.....###.#.....#", // 26
                "#.##.##.#...###...#.##.##.#", // 27
                "#.#...#.#.#.....#.#.#...#.#", // 28
                "#o#...#...#.###.#...#...#.#", // 29 — Pellet #2 (Section C West)
                "###########################"  // 30
            )
        ),

        // =====================================================================
        // Stage 6: ABYSS — Rift Islands -> Watchtower Rift -> Throne of Ash
        // =====================================================================
        MazeLayout(
            index = 5,
            name = "Abyss",
            subtitle = "Rift Islands • Watchtower • Throne",
            sections = listOf(
                MazeSectionMeta(0, "Rift Islands", 0xFFEF4444, 0xFF13080C, 0xFF1D0D13),
                MazeSectionMeta(1, "Watchtower Rift", 0xFFA855F7, 0xFF0E0819, 0xFF170D29),
                MazeSectionMeta(2, "Throne of Ash", 0xFF38BDF8, 0xFF070E1A, 0xFF0E192E)
            ),
            rows = listOf(
                "###########################", // 00
                "#o..#...#...#.#...#...#...#", // 01 — Pellet #1 (Section A West)
                "#.#.#.#.#.#.#.#.#.#.#.#.#.#", // 02
                "#.#...#...#.....#...#...#.#", // 03
                "#.#####.###.###.###.#####.#", // 04
                "#...#...#... P ...#...#...#", // 05 — Player spawn
                "#.#.#.#.#.###.###.#.#.#.#.#", // 06
                "#.#...#...#...H.#...#...#.#", // 07
                "###.#####.###.###.#####.###", // 08
                "#...#...#...# #...#...#...#", // 09
                "#.#.#.#.###.#.#.###.#.#.#.#", // 10 — Tunnel gates (1,3,5,7,11,13,15,19,21,23,25)
                "#.#.#.#.#...#W#...#.#.#.#.#", // 11 — Section B: Watchtower Rift
                "#.#.#.#.#.###.###.#.#.#.#.#", // 12
                "#.#...#...#..R..#...#...#.#", // 13
                "#.#####.#.#.###.#.#.#####.#", // 14
                "T.......#.#..A..#.#.......T", // 15 — Abyss warp tunnel
                "#.#####.#.#.###.#.#.#####.#", // 16
                "#.#...#...#..S..#...#...#.#", // 17
                "#.#.#.###.###.###.###.#.#.#", // 18
                "#...#...#...# #...#...#...#", // 19
                "#####.#.#####.#####.#.#####", // 20 — Tunnel gates (5,7,13,19,21)
                "#.....#.#...#.#...#.#.....#", // 21 — Section C: Throne of Ash
                "#.#####.#.#.#.#.#.#.#####.#", // 22
                "#.#...#...#..X..#...#...#.#", // 23
                "#.#.#.#####.###.#####.#.#.#", // 24
                "#.#.#.....#.. ..#.....#.#.#", // 25
                "#.#.#####.#.#.#.#.#####.#.#", // 26
                "#...#...#...#.#...#...#...#", // 27
                "#.###.#.###.#.#.###.#.###.#", // 28
                "#.....#.....#.#.....#....o#", // 29 — Pellet #2 (Section C East)
                "###########################"  // 30
            )
        )
    )

    fun layoutForStage(stageNumber: Int): MazeLayout {
        val safeStage = stageNumber.coerceAtLeast(1)
        val idx = (safeStage - 1) % layouts.size
        return layouts[idx]
    }

    fun cycleForStage(stageNumber: Int): Int {
        return ((stageNumber.coerceAtLeast(1) - 1) / layouts.size) + 1
    }

    fun parseStage(stageNumber: Int): ParsedMaze {
        val layout = layoutForStage(stageNumber)
        val width = layout.width
        val height = layout.height
        val tiles = Array(height) { Array(width) { TileType.WALL } }
        var playerSpawn = GridPos(width / 2, 5)
        val enemySpawns = mutableListOf<Pair<EnemyType, GridPos>>()
        val dots = mutableSetOf<Int>()
        val embers = mutableSetOf<Int>()
        val tunnelRows = mutableSetOf<Int>()

        for (y in 0 until height) {
            for (x in 0 until width) {
                val c = layout.charAt(x, y)
                val code = y * width + x
                when (c) {
                    '#' -> tiles[y][x] = TileType.WALL
                    'T' -> {
                        tiles[y][x] = TileType.TUNNEL
                        tunnelRows.add(y)
                    }
                    '.' -> {
                        tiles[y][x] = TileType.CORRIDOR
                        dots.add(code)
                    }
                    'o' -> {
                        tiles[y][x] = TileType.CORRIDOR
                        embers.add(code)
                    }
                    'P' -> {
                        tiles[y][x] = TileType.CORRIDOR
                        playerSpawn = GridPos(x, y)
                    }
                    'H' -> {
                        tiles[y][x] = TileType.CORRIDOR
                        enemySpawns.add(EnemyType.HUNTER to GridPos(x, y))
                    }
                    'W' -> {
                        tiles[y][x] = TileType.CORRIDOR
                        enemySpawns.add(EnemyType.WRAITH to GridPos(x, y))
                    }
                    'S' -> {
                        tiles[y][x] = TileType.CORRIDOR
                        enemySpawns.add(EnemyType.SENTINEL to GridPos(x, y))
                    }
                    'R' -> {
                        tiles[y][x] = TileType.CORRIDOR
                        enemySpawns.add(EnemyType.REAPER to GridPos(x, y))
                    }
                    'A' -> {
                        tiles[y][x] = TileType.CORRIDOR
                        enemySpawns.add(EnemyType.WATCHER to GridPos(x, y))
                    }
                    'X' -> {
                        tiles[y][x] = TileType.CORRIDOR
                        enemySpawns.add(EnemyType.EXECUTIONER to GridPos(x, y))
                    }
                    else -> tiles[y][x] = TileType.CORRIDOR
                }
            }
        }

        // Cycle 2+ escalates pressure with extra stalkers placed on existing Section B/C spawns
        val cycle = cycleForStage(stageNumber)
        if (cycle >= 2 && enemySpawns.size < 8) {
            val extraTypes = listOf(EnemyType.HUNTER, EnemyType.REAPER, EnemyType.WRAITH)
            val fallbackPos = enemySpawns.lastOrNull()?.second ?: GridPos(width / 2, 15)
            for (i in 0 until (cycle - 1).coerceAtMost(2)) {
                enemySpawns.add(extraTypes[(stageNumber + i) % extraTypes.size] to fallbackPos)
            }
        }

        return ParsedMaze(
            layout = layout,
            tiles = tiles,
            playerSpawn = playerSpawn,
            enemySpawns = enemySpawns,
            initialDots = dots,
            initialEmbers = embers,
            tunnelRows = tunnelRows
        )
    }

    /**
     * BFS flood-fill from start tile returning all reachable encoded tile positions.
     */
    fun reachableTiles(maze: ParsedMaze, start: GridPos = maze.playerSpawn): Set<Int> {
        val visited = mutableSetOf<Int>()
        val queue = ArrayDeque<GridPos>()
        queue.add(start)
        visited.add(maze.encode(start.x, start.y))
        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            for (d in Direction.entries) {
                val rawX = cur.x + d.dx
                val ny = cur.y + d.dy
                if (!maze.isWalkable(rawX, ny)) continue
                val nx = maze.wrapX(rawX, ny)
                val code = maze.encode(nx, ny)
                if (visited.add(code)) {
                    queue.add(GridPos(nx, ny))
                }
            }
        }
        return visited
    }
}
