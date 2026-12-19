package com.example.ui.game

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import com.example.game.EnemyAiPhase
import com.example.game.EnemyType
import com.example.game.GameSimulation
import com.example.game.TileType
import com.example.ui.game.PixelSprites.drawEnemy
import com.example.ui.game.PixelSprites.drawPlayer
import com.example.ui.game.PixelSprites.drawWallTile
import com.example.ui.theme.BrightGold
import com.example.ui.theme.CrimsonBright
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmberAmber
import com.example.ui.theme.EstusGreen
import com.example.ui.theme.MutedGold
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.VoidBlack
import com.example.ui.theme.WraithVioletBright
import kotlin.math.sin

/**
 * Zoomed-in player-following Canvas renderer with:
 * - Viewport culling (draws only visible tiles + 1-tile safety margin)
 * - Distinct per-section stone palettes, wall accents & tunnel arch markers
 * - Classic glowing Power Pellets & frightened/resistant enemy visuals
 * - Compact corner fog-of-war mini-radar for multi-section navigation
 */
@Composable
fun MazeCanvas(
    simulation: GameSimulation,
    frameTick: () -> Long,
    crtEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    val calloutPaint = remember {
        Paint().apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.MONOSPACE
            isFakeBoldText = true
            isAntiAlias = true
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        frameTick()

        val maze = simulation.maze
        val cols = maze.width
        val rows = maze.height

        val bounds = simulation.camera.computeBounds(
            viewWidth = size.width,
            viewHeight = size.height,
            mazeWidth = cols,
            mazeHeight = rows
        )
        val cellSize = bounds.cellSize

        val shakeX = if (simulation.shakeTimer > 0f) {
            sin(simulation.elapsedTime * 75f) * simulation.shakeIntensity
        } else 0f
        val shakeY = if (simulation.shakeTimer > 0f) {
            sin(simulation.elapsedTime * 92f) * simulation.shakeIntensity * 0.7f
        } else 0f

        drawRect(VoidBlack, Offset.Zero, size)

        translate(left = -bounds.originScreenX + shakeX, top = -bounds.originScreenY + shakeY) {
            // 1. Visible tiles & walls ONLY (viewport culling!)
            for (y in bounds.minRow..bounds.maxRow) {
                val section = maze.layout.sectionAtRow(y)
                val wallAccent = Color(section.wallAccentHex)
                val floorBase = Color(section.floorBaseHex)
                val floorAlt = Color(section.floorAltHex)
                val isTunnelGateRow = (y == 10 || y == 20)

                for (x in bounds.minCol..bounds.maxCol) {
                    val tile = maze.tiles[y][x]
                    val px = x * cellSize
                    val py = y * cellSize

                    if (tile == TileType.WALL) {
                        drawWallTile(
                            x = px,
                            y = py,
                            size = cellSize,
                            openTop = y > 0 && maze.tiles[y - 1][x] != TileType.WALL,
                            openBottom = y < rows - 1 && maze.tiles[y + 1][x] != TileType.WALL,
                            openLeft = x > 0 && maze.tiles[y][x - 1] != TileType.WALL,
                            openRight = x < cols - 1 && maze.tiles[y][x + 1] != TileType.WALL,
                            accentColor = wallAccent
                        )
                    } else if (tile == TileType.TUNNEL) {
                        drawRect(
                            color = ElectricBlue.copy(alpha = 0.16f),
                            topLeft = Offset(px, py),
                            size = Size(cellSize, cellSize)
                        )
                        drawLine(
                            color = ElectricBlue.copy(alpha = 0.55f),
                            start = Offset(px + cellSize * 0.2f, py + cellSize * 0.5f),
                            end = Offset(px + cellSize * 0.8f, py + cellSize * 0.5f),
                            strokeWidth = 2.5f
                        )
                    } else {
                        val isAlt = (x + y) % 2 == 0
                        drawRect(
                            color = if (isAlt) floorAlt else floorBase,
                            topLeft = Offset(px, py),
                            size = Size(cellSize + 0.5f, cellSize + 0.5f)
                        )
                        // Highlight section-connecting tunnel archways distinctly!
                        if (isTunnelGateRow) {
                            drawRect(
                                color = wallAccent.copy(alpha = 0.20f),
                                topLeft = Offset(px, py),
                                size = Size(cellSize, cellSize)
                            )
                            drawLine(
                                color = wallAccent.copy(alpha = 0.65f),
                                start = Offset(px + cellSize * 0.15f, py + cellSize * 0.2f),
                                end = Offset(px + cellSize * 0.85f, py + cellSize * 0.2f),
                                strokeWidth = 2f
                            )
                            drawLine(
                                color = wallAccent.copy(alpha = 0.65f),
                                start = Offset(px + cellSize * 0.15f, py + cellSize * 0.8f),
                                end = Offset(px + cellSize * 0.85f, py + cellSize * 0.8f),
                                strokeWidth = 2f
                            )
                        }
                    }
                }
            }

            // 2. Visible Soul Dots & Glowing Power Pellets (exactly 2 per level!)
            val dotRadius = (cellSize * 0.115f).coerceAtLeast(3f)
            val emberPulse = 1f + 0.22f * sin(simulation.elapsedTime * 7.5f)

            for (code in simulation.activeDots) {
                val x = maze.decodeX(code)
                val y = maze.decodeY(code)
                if (x !in bounds.minCol..bounds.maxCol || y !in bounds.minRow..bounds.maxRow) continue
                val cx = (x + 0.5f) * cellSize
                val cy = (y + 0.5f) * cellSize
                drawRect(
                    color = MutedGold,
                    topLeft = Offset(cx - dotRadius, cy - dotRadius),
                    size = Size(dotRadius * 2f, dotRadius * 2f)
                )
            }
            for (code in simulation.activeEmbers) {
                val x = maze.decodeX(code)
                val y = maze.decodeY(code)
                if (x !in bounds.minCol..bounds.maxCol || y !in bounds.minRow..bounds.maxRow) continue
                val cx = (x + 0.5f) * cellSize
                val cy = (y + 0.5f) * cellSize
                drawCircle(
                    color = EmberAmber.copy(alpha = 0.30f),
                    radius = cellSize * 0.44f * emberPulse,
                    center = Offset(cx, cy)
                )
                drawCircle(
                    color = BrightGold.copy(alpha = 0.72f),
                    radius = cellSize * 0.34f * emberPulse,
                    center = Offset(cx, cy),
                    style = Stroke(width = 2.5f)
                )
                drawCircle(
                    color = BrightGold,
                    radius = cellSize * 0.22f * emberPulse,
                    center = Offset(cx, cy)
                )
                drawCircle(
                    color = Color.White,
                    radius = cellSize * 0.10f * emberPulse,
                    center = Offset(cx, cy)
                )
            }

            // 3. Enemy telegraphs (culled safely)
            for (enemy in simulation.enemies) {
                if (enemy.phase == EnemyAiPhase.BANISHED) continue

                if (enemy.type == EnemyType.WRAITH && enemy.phase == EnemyAiPhase.TELEGRAPH) {
                    val tx = (enemy.telegraphTargetX + 0.5f) * cellSize
                    val ty = (enemy.telegraphTargetY + 0.5f) * cellSize
                    val pulse = 0.35f + 0.25f * sin(simulation.elapsedTime * 16f)
                    drawCircle(
                        color = WraithVioletBright.copy(alpha = 0.28f),
                        radius = cellSize * (0.55f + pulse * 0.3f),
                        center = Offset(tx, ty)
                    )
                    drawCircle(
                        color = WraithVioletBright,
                        radius = cellSize * 0.58f,
                        center = Offset(tx, ty),
                        style = Stroke(width = 3f)
                    )
                }

                if (enemy.type == EnemyType.WRAITH && enemy.phase == EnemyAiPhase.ACTION && enemy.pulseRadius > 0f) {
                    val ecx = (enemy.x + 0.5f) * cellSize
                    val ecy = (enemy.y + 0.5f) * cellSize
                    drawCircle(
                        color = WraithVioletBright.copy(alpha = 0.85f),
                        radius = enemy.pulseRadius * cellSize,
                        center = Offset(ecx, ecy),
                        style = Stroke(width = 4.5f)
                    )
                }

                if (enemy.type == EnemyType.EXECUTIONER && enemy.phase == EnemyAiPhase.TELEGRAPH) {
                    val sx = (enemy.x + 0.5f) * cellSize
                    val sy = (enemy.y + 0.5f) * cellSize
                    val tx = (enemy.telegraphTargetX + 0.5f) * cellSize
                    val ty = (enemy.telegraphTargetY + 0.5f) * cellSize
                    drawLine(
                        color = CrimsonBright.copy(alpha = 0.35f + 0.25f * sin(simulation.elapsedTime * 22f)),
                        start = Offset(sx, sy),
                        end = Offset(tx, ty),
                        strokeWidth = cellSize * 0.55f
                    )
                    drawLine(
                        color = BrightGold.copy(alpha = 0.8f),
                        start = Offset(sx, sy),
                        end = Offset(tx, ty),
                        strokeWidth = 2.5f
                    )
                }

                if ((enemy.type == EnemyType.SENTINEL || enemy.type == EnemyType.WATCHER) &&
                    enemy.phase == EnemyAiPhase.TELEGRAPH
                ) {
                    val sx = (enemy.x + 0.5f) * cellSize
                    val sy = (enemy.y + 0.5f) * cellSize
                    val len = cellSize * 2.8f
                    drawLine(
                        color = if (enemy.type == EnemyType.WATCHER) WraithVioletBright else NeonCyan,
                        start = Offset(sx, sy),
                        end = Offset(sx + enemy.chargeDir.dx * len, sy + enemy.chargeDir.dy * len),
                        strokeWidth = 2.5f
                    )
                }
            }

            // 4. Visible Enemies (distinct frightened & power-resistant states)
            val powerRemaining = simulation.player.emberTimer
            val playerEmbered = powerRemaining > 0f
            val powerWarningBlink = playerEmbered && powerRemaining < 2.2f &&
                ((simulation.elapsedTime * 10f).toInt() % 2 == 0)

            for (enemy in simulation.enemies) {
                if (enemy.phase == EnemyAiPhase.BANISHED) continue
                if (enemy.tileX !in (bounds.minCol - 1)..(bounds.maxCol + 1) ||
                    enemy.tileY !in (bounds.minRow - 1)..(bounds.maxRow + 1)
                ) continue
                val ecx = (enemy.x + 0.5f) * cellSize
                val ecy = (enemy.y + 0.5f) * cellSize
                drawEnemy(
                    type = enemy.type,
                    cx = ecx,
                    cy = ecy,
                    cellSize = cellSize,
                    animPhase = enemy.animPhase,
                    isTelegraphing = enemy.phase == EnemyAiPhase.TELEGRAPH,
                    isStunned = enemy.phase == EnemyAiPhase.STUNNED,
                    isVulnerable = playerEmbered && !enemy.type.powerResistant,
                    isFrightened = enemy.phase == EnemyAiPhase.FRIGHTENED,
                    isPowerWarningBlink = powerWarningBlink,
                    isResistingPower = playerEmbered && enemy.type.powerResistant
                )
            }

            // 5. Player
            val p = simulation.player
            val pcx = (p.x + 0.5f) * cellSize
            val pcy = (p.y + 0.5f) * cellSize
            if (p.estusFlashTimer > 0f) {
                drawCircle(
                    color = EstusGreen.copy(alpha = p.estusFlashTimer * 0.55f),
                    radius = cellSize * 0.72f,
                    center = Offset(pcx, pcy)
                )
            }
            val invulnBlink = !playerEmbered && p.invulnTimer > 0f && p.dodgeTimer <= 0f &&
                ((simulation.elapsedTime * 18f).toInt() % 2 == 0)
            drawPlayer(
                cx = pcx,
                cy = pcy,
                cellSize = cellSize,
                dir = p.dir,
                mouthPhase = p.mouthPhase,
                isDodging = p.dodgeTimer > 0f,
                isParrying = p.parryTimer > 0f,
                isEmbered = playerEmbered,
                isPowerWarningBlink = powerWarningBlink,
                isInvulnBlink = invulnBlink
            )

            // 6. Visible Projectiles
            for (proj in simulation.projectiles) {
                val px = (proj.x + 0.5f) * cellSize
                val py = (proj.y + 0.5f) * cellSize
                val color = when {
                    proj.reflected -> NeonCyan
                    proj.isViolet -> WraithVioletBright
                    else -> CrimsonBright
                }
                drawCircle(color.copy(alpha = 0.35f), cellSize * 0.28f, Offset(px, py))
                val core = cellSize * 0.14f
                drawRect(color, Offset(px - core, py - core), Size(core * 2f, core * 2f))
                drawRect(Color.White, Offset(px - core * 0.45f, py - core * 0.45f), Size(core * 0.9f, core * 0.9f))
            }

            // 7. Floating Callouts
            calloutPaint.textSize = (cellSize * 0.34f).coerceAtLeast(20f)
            for (c in simulation.callouts) {
                val progress = 1f - (c.life / c.maxLife)
                val cx = (c.x + 0.5f) * cellSize
                val cy = (c.y + 0.5f - progress * 0.9f) * cellSize
                val alpha = (1f - progress).coerceIn(0f, 1f)
                calloutPaint.color = VoidBlack.copy(alpha = alpha * 0.85f).toArgb()
                drawContext.canvas.nativeCanvas.drawText(c.text, cx + 2f, cy + 2f, calloutPaint)
                calloutPaint.color = Color(c.colorArgb).copy(alpha = alpha).toArgb()
                drawContext.canvas.nativeCanvas.drawText(c.text, cx, cy, calloutPaint)
            }
        }

        // 8. Compact fog-of-war corner mini-radar (reveals multi-section layout as you explore!)
        drawMiniRadar(simulation)

        // 9. Screen flash feedback
        if (simulation.screenFlashAlpha > 0f) {
            drawRect(
                color = Color(simulation.screenFlashColorArgb).copy(alpha = simulation.screenFlashAlpha),
                topLeft = Offset.Zero,
                size = size
            )
        }

        // 10. Optional CRT scanlines overlay
        if (crtEnabled) {
            var y = 0f
            val scanColor = Color.Black.copy(alpha = 0.15f)
            while (y < size.height) {
                drawLine(scanColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.5f)
                y += 6f
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawMiniRadar(
    simulation: GameSimulation
) {
    val maze = simulation.maze
    val tilePx = 3.2f
    val pad = 12f
    val mapW = maze.width * tilePx
    val mapH = maze.height * tilePx
    val left = size.width - mapW - pad
    val top = pad

    // Translucent dark radar bezel
    drawRect(
        color = VoidBlack.copy(alpha = 0.72f),
        topLeft = Offset(left - 3f, top - 3f),
        size = Size(mapW + 6f, mapH + 6f)
    )
    drawRect(
        color = ElectricBlue.copy(alpha = 0.55f),
        topLeft = Offset(left - 3f, top - 3f),
        size = Size(mapW + 6f, mapH + 6f),
        style = Stroke(width = 1.5f)
    )

    val explored = simulation.exploredTiles
    for (y in 0 until maze.height) {
        for (x in 0 until maze.width) {
            val code = maze.encode(x, y)
            if (code !in explored.indices || !explored[code]) continue
            if (maze.tiles[y][x] == TileType.WALL) {
                val accent = Color(maze.layout.sectionAtRow(y).wallAccentHex)
                drawRect(
                    color = accent.copy(alpha = 0.50f),
                    topLeft = Offset(left + x * tilePx, top + y * tilePx),
                    size = Size(tilePx, tilePx)
                )
            }
        }
    }

    // Always ping remaining Power Pellets subtly on radar so multi-section strategy reads clearly
    val blink = 0.55f + 0.45f * sin(simulation.elapsedTime * 6f)
    for (code in simulation.activeEmbers) {
        val x = maze.decodeX(code)
        val y = maze.decodeY(code)
        drawCircle(
            color = BrightGold.copy(alpha = blink),
            radius = tilePx * 1.15f,
            center = Offset(left + (x + 0.5f) * tilePx, top + (y + 0.5f) * tilePx)
        )
    }

    // Nearby visible enemies on radar
    for (enemy in simulation.enemies) {
        if (enemy.phase == EnemyAiPhase.BANISHED) continue
        val code = maze.encode(enemy.tileX, enemy.tileY)
        if (code in explored.indices && explored[code]) {
            drawCircle(
                color = if (enemy.phase == EnemyAiPhase.FRIGHTENED) NeonCyan else CrimsonBright,
                radius = tilePx * 0.72f,
                center = Offset(left + (enemy.x + 0.5f) * tilePx, top + (enemy.y + 0.5f) * tilePx)
            )
        }
    }

    // Player beacon
    drawCircle(
        color = Color.White,
        radius = tilePx * 1.05f,
        center = Offset(
            left + (simulation.player.x + 0.5f) * tilePx,
            top + (simulation.player.y + 0.5f) * tilePx
        )
    )
}
