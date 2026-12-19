package com.example.ui.game

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.game.Direction
import com.example.game.EnemyType
import com.example.game.RelicId
import com.example.ui.theme.BrightGold
import com.example.ui.theme.Crimson
import com.example.ui.theme.CrimsonBright
import com.example.ui.theme.CrimsonDark
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmberAmber
import com.example.ui.theme.EstusGreen
import com.example.ui.theme.MutedGold
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SteelDark
import com.example.ui.theme.SteelGrey
import com.example.ui.theme.SteelLight
import com.example.ui.theme.VoidBlack
import com.example.ui.theme.WraithViolet
import com.example.ui.theme.WraithVioletBright
import com.example.ui.theme.WraithVioletDark
import kotlin.math.sin

/**
 * Handcrafted retro 1980s pixel-art sprite renderers for the player,
 * all six visually distinct enemies, and all six relics.
 * Every enemy has a completely unique silhouette, never a recolor!
 */
object PixelSprites {

    private fun DrawScope.px(
        originX: Float,
        originY: Float,
        unit: Float,
        gx: Int,
        gy: Int,
        gw: Int = 1,
        gh: Int = 1,
        color: Color
    ) {
        drawRect(
            color = color,
            topLeft = Offset(originX + gx * unit, originY + gy * unit),
            size = Size(gw * unit + 0.5f, gh * unit + 0.5f)
        )
    }

    /**
     * Draw pixel-art armored Pac-Knight player facing [dir], with animated chomp,
     * dodge ghosting, parry golden buckler aura, and Soul Ember crown glow.
     */
    fun DrawScope.drawPlayer(
        cx: Float,
        cy: Float,
        cellSize: Float,
        dir: Direction,
        mouthPhase: Float,
        isDodging: Boolean,
        isParrying: Boolean,
        isEmbered: Boolean,
        isPowerWarningBlink: Boolean = false,
        isInvulnBlink: Boolean
    ) {
        if (isInvulnBlink) return

        val size = cellSize * (if (isEmbered) 1.0f else 0.92f)
        val unit = size / 10f
        val ox = cx - size / 2f
        val oy = cy - size / 2f

        val bodyColor = when {
            isEmbered && isPowerWarningBlink -> Color.White
            isEmbered -> BrightGold
            isDodging -> ElectricBlue
            else -> BrightGold
        }
        val shadeColor = when {
            isEmbered && isPowerWarningBlink -> ElectricBlue
            isEmbered -> EmberAmber
            isDodging -> NeonCyan
            else -> MutedGold
        }

        // Animated dual Power Pellet invincibility aura
        if (isEmbered) {
            val pulse = 1f + 0.14f * sin(mouthPhase * 2.2f)
            drawCircle(
                color = (if (isPowerWarningBlink) NeonCyan else EmberAmber).copy(alpha = 0.28f),
                radius = cellSize * 0.72f * pulse,
                center = Offset(cx, cy)
            )
            drawCircle(
                color = if (isPowerWarningBlink) Color.White else BrightGold,
                radius = cellSize * 0.58f * pulse,
                center = Offset(cx, cy),
                style = Stroke(width = 3.0f)
            )
        }

        // Rounded pixel body silhouette (10x10 grid)
        px(ox, oy, unit, 3, 1, 4, 1, bodyColor)
        px(ox, oy, unit, 2, 2, 6, 1, bodyColor)
        px(ox, oy, unit, 1, 3, 8, 4, bodyColor)
        px(ox, oy, unit, 2, 7, 6, 1, shadeColor)
        px(ox, oy, unit, 3, 8, 4, 1, shadeColor)

        // Small dark-fantasy steel crown crest on top
        px(ox, oy, unit, 3, 0, 1, 1, SteelLight)
        px(ox, oy, unit, 5, 0, 1, 1, SteelLight)
        px(ox, oy, unit, 7, 0, 1, 1, SteelLight)
        px(ox, oy, unit, 3, 1, 5, 1, SteelGrey)

        // Cut animated chomping mouth in facing direction
        val chompOpen = ((sin(mouthPhase) + 1f) * 0.5f) > 0.35f
        if (chompOpen) {
            when (dir) {
                Direction.RIGHT -> {
                    px(ox, oy, unit, 5, 4, 4, 2, VoidBlack)
                    px(ox, oy, unit, 7, 3, 2, 4, VoidBlack)
                }
                Direction.LEFT -> {
                    px(ox, oy, unit, 1, 4, 4, 2, VoidBlack)
                    px(ox, oy, unit, 1, 3, 2, 4, VoidBlack)
                }
                Direction.UP -> {
                    px(ox, oy, unit, 4, 1, 2, 4, VoidBlack)
                    px(ox, oy, unit, 3, 1, 4, 2, VoidBlack)
                }
                Direction.DOWN -> {
                    px(ox, oy, unit, 4, 5, 2, 4, VoidBlack)
                    px(ox, oy, unit, 3, 7, 4, 2, VoidBlack)
                }
            }
        }

        // Glowing electric-cyan knight visor slit
        when (dir) {
            Direction.RIGHT -> px(ox, oy, unit, 5, 2, 3, 1, NeonCyan)
            Direction.LEFT -> px(ox, oy, unit, 2, 2, 3, 1, NeonCyan)
            Direction.UP -> px(ox, oy, unit, 2, 4, 1, 2, NeonCyan)
            Direction.DOWN -> px(ox, oy, unit, 2, 3, 2, 1, NeonCyan)
        }

        // Parry active golden/cyan buckler arc
        if (isParrying) {
            drawCircle(
                color = NeonCyan.copy(alpha = 0.25f),
                radius = cellSize * 0.62f,
                center = Offset(cx, cy)
            )
            drawCircle(
                color = BrightGold,
                radius = cellSize * 0.58f,
                center = Offset(cx, cy),
                style = Stroke(width = 3.5f)
            )
        }
    }

    /**
     * Dispatch enemy drawing by type with distinct 12x12 pixel-art silhouettes.
     */
    fun DrawScope.drawEnemy(
        type: EnemyType,
        cx: Float,
        cy: Float,
        cellSize: Float,
        animPhase: Float,
        isTelegraphing: Boolean,
        isStunned: Boolean,
        isVulnerable: Boolean,
        isFrightened: Boolean = false,
        isPowerWarningBlink: Boolean = false,
        isResistingPower: Boolean = false,
        isSilhouette: Boolean = false
    ) {
        val jitter = if (isFrightened) sin(animPhase * 9f) * cellSize * 0.04f else 0f
        val bob = (sin(animPhase) * cellSize * 0.045f)
        val size = cellSize * 0.98f
        val unit = size / 12f
        val ox = cx - size / 2f + jitter
        val oy = cy - size / 2f + bob

        val silhouetteColor = Color(0xFF1E293B)

        // Telegraph pulsing danger ring behind sprite
        if (isTelegraphing && !isSilhouette) {
            drawCircle(
                color = CrimsonBright.copy(alpha = 0.28f + 0.18f * sin(animPhase * 4f)),
                radius = cellSize * 0.62f,
                center = Offset(cx, cy)
            )
            drawCircle(
                color = BrightGold,
                radius = cellSize * 0.56f,
                center = Offset(cx, cy),
                style = Stroke(width = 2.5f)
            )
        }

        // Frightened outline pulse (classic flashing blue/white near expiration!)
        if (isFrightened && !isSilhouette) {
            val ringCol = if (isPowerWarningBlink) Color.White else ElectricBlue
            drawCircle(
                color = ringCol.copy(alpha = 0.24f),
                radius = cellSize * 0.58f,
                center = Offset(cx, cy)
            )
            drawCircle(
                color = ringCol.copy(alpha = 0.85f),
                radius = cellSize * 0.52f,
                center = Offset(cx, cy),
                style = Stroke(width = 2.0f)
            )
        } else if (isResistingPower && !isSilhouette) {
            // Amber resistance shield clearly communicates Watcher/Executioner resistance!
            drawCircle(
                color = EmberAmber.copy(alpha = 0.22f),
                radius = cellSize * 0.62f,
                center = Offset(cx, cy)
            )
            drawCircle(
                color = EmberAmber,
                radius = cellSize * 0.58f,
                center = Offset(cx, cy),
                style = Stroke(width = 3.0f)
            )
        } else if (isVulnerable && !isSilhouette) {
            drawCircle(
                color = ElectricBlue.copy(alpha = 0.7f),
                radius = cellSize * 0.52f,
                center = Offset(cx, cy),
                style = Stroke(width = 2.0f)
            )
        }

        val showAsBlue = isFrightened && !isPowerWarningBlink
        when (type) {
            EnemyType.HUNTER -> drawHunter(ox, oy, unit, isSilhouette, showAsBlue, isTelegraphing)
            EnemyType.WRAITH -> drawWraith(ox, oy, unit, isSilhouette, showAsBlue, animPhase)
            EnemyType.SENTINEL -> drawSentinel(ox, oy, unit, isSilhouette, showAsBlue, isTelegraphing)
            EnemyType.REAPER -> drawReaper(ox, oy, unit, isSilhouette, showAsBlue, isTelegraphing)
            EnemyType.WATCHER -> drawWatcher(ox, oy, unit, isSilhouette, showAsBlue, isTelegraphing)
            EnemyType.EXECUTIONER -> drawExecutioner(ox, oy, unit, isSilhouette, showAsBlue, isTelegraphing)
        }

        // Panicked squiggle mouth overlay when frightened
        if (isFrightened && !isSilhouette) {
            val eyeCol = if (isPowerWarningBlink) CrimsonBright else Color.White
            px(ox, oy, unit, 4, 5, 1, 1, eyeCol)
            px(ox, oy, unit, 7, 5, 1, 1, eyeCol)
            px(ox, oy, unit, 3, 7, 6, 1, eyeCol)
        }

        // Stunned orbiting pixel stars above enemy
        if (isStunned && !isSilhouette) {
            val sx = cx + sin(animPhase * 2.5f) * cellSize * 0.28f
            val sy = cy - cellSize * 0.45f
            drawRect(BrightGold, Offset(sx - 3f, sy - 3f), Size(6f, 6f))
            drawRect(NeonCyan, Offset(cx - (sx - cx) - 3f, sy - 3f), Size(6f, 6f))
        }
        if (isSilhouette) {
            px(ox, oy, unit, 5, 4, 2, 1, silhouetteColor.copy(alpha = 0.9f))
        }
    }

    // 1. HUNTER — Crimson horned beast with fangs
    private fun DrawScope.drawHunter(
        ox: Float, oy: Float, u: Float,
        silhouette: Boolean, vulnerable: Boolean, telegraph: Boolean
    ) {
        val main = when {
            silhouette -> Color(0xFF0F172A)
            vulnerable -> ElectricBlue
            telegraph -> CrimsonBright
            else -> Crimson
        }
        val dark = if (silhouette) Color(0xFF0F172A) else CrimsonDark
        val horn = if (silhouette) Color(0xFF1E293B) else Color(0xFFE2E8F0)
        val eye = if (silhouette) Color(0xFF334155) else BrightGold

        // Curved beast horns
        px(ox, oy, u, 1, 0, 2, 2, horn)
        px(ox, oy, u, 9, 0, 2, 2, horn)
        px(ox, oy, u, 2, 2, 1, 2, horn)
        px(ox, oy, u, 9, 2, 1, 2, horn)
        // Broad beast head
        px(ox, oy, u, 3, 2, 6, 6, main)
        px(ox, oy, u, 2, 4, 8, 5, main)
        // Dark jaw & clawed legs
        px(ox, oy, u, 3, 8, 6, 2, dark)
        px(ox, oy, u, 2, 9, 2, 2, main)
        px(ox, oy, u, 8, 9, 2, 2, main)
        px(ox, oy, u, 5, 10, 2, 1, dark)
        if (!silhouette) {
            // Fierce glowing eyes + white fangs
            px(ox, oy, u, 3, 4, 2, 2, eye)
            px(ox, oy, u, 7, 4, 2, 2, eye)
            px(ox, oy, u, 4, 7, 1, 2, Color.White)
            px(ox, oy, u, 7, 7, 1, 2, Color.White)
        }
    }

    // 2. WRAITH — Translucent tattered violet phantom with ragged tail
    private fun DrawScope.drawWraith(
        ox: Float, oy: Float, u: Float,
        silhouette: Boolean, vulnerable: Boolean, animPhase: Float
    ) {
        val alpha = if (silhouette) 1f else (0.72f + 0.18f * sin(animPhase * 1.5f))
        val body = when {
            silhouette -> Color(0xFF0F172A)
            vulnerable -> ElectricBlue.copy(alpha = alpha)
            else -> WraithViolet.copy(alpha = alpha)
        }
        val glow = if (silhouette) Color(0xFF1E293B) else WraithVioletBright
        val dark = if (silhouette) Color(0xFF0F172A) else WraithVioletDark

        // Pointed spirit hood
        px(ox, oy, u, 5, 0, 2, 2, body)
        px(ox, oy, u, 4, 2, 4, 2, body)
        px(ox, oy, u, 2, 4, 8, 4, body)
        // Tattered spectral arms
        px(ox, oy, u, 1, 5, 1, 3, glow.copy(alpha = alpha))
        px(ox, oy, u, 10, 5, 1, 3, glow.copy(alpha = alpha))
        // Floating spectral wispy tail
        val sway = if (sin(animPhase * 2f) > 0f) 1 else 0
        px(ox, oy, u, 3, 8, 2, 2, body)
        px(ox, oy, u, 5 + sway, 8, 2, 3, dark.copy(alpha = alpha))
        px(ox, oy, u, 8, 8, 1, 2, body)
        if (!silhouette) {
            px(ox, oy, u, 4, 4, 1, 2, Color.White)
            px(ox, oy, u, 7, 4, 1, 2, Color.White)
            px(ox, oy, u, 5, 6, 2, 1, NeonCyan)
        }
    }

    // 3. SENTINEL — Steel-armored boxy knight with glowing cyan visor & cannon shoulder
    private fun DrawScope.drawSentinel(
        ox: Float, oy: Float, u: Float,
        silhouette: Boolean, vulnerable: Boolean, telegraph: Boolean
    ) {
        val armor = when {
            silhouette -> Color(0xFF0F172A)
            vulnerable -> ElectricBlue
            else -> SteelGrey
        }
        val highlight = if (silhouette) Color(0xFF1E293B) else SteelLight
        val dark = if (silhouette) Color(0xFF0F172A) else SteelDark
        val visor = if (telegraph) CrimsonBright else NeonCyan

        // Plumed knight helm
        px(ox, oy, u, 4, 1, 4, 1, highlight)
        px(ox, oy, u, 3, 2, 6, 4, armor)
        // Heavy pauldrons
        px(ox, oy, u, 1, 5, 10, 4, armor)
        px(ox, oy, u, 1, 5, 2, 2, highlight)
        px(ox, oy, u, 9, 5, 2, 2, highlight)
        // Armored greaves
        px(ox, oy, u, 3, 9, 2, 3, dark)
        px(ox, oy, u, 7, 9, 2, 3, dark)
        if (!silhouette) {
            // Cyan glowing slit visor & chest core
            px(ox, oy, u, 3, 3, 6, 1, VoidBlack)
            px(ox, oy, u, 4, 3, 4, 1, visor)
            px(ox, oy, u, 5, 6, 2, 2, visor)
        }
    }

    // 4. REAPER — Dark crimson hooded silhouette wielding a tall silver scythe
    private fun DrawScope.drawReaper(
        ox: Float, oy: Float, u: Float,
        silhouette: Boolean, vulnerable: Boolean, telegraph: Boolean
    ) {
        val cloak = when {
            silhouette -> Color(0xFF0F172A)
            vulnerable -> ElectricBlue
            telegraph -> CrimsonBright
            else -> CrimsonDark
        }
        val trim = if (silhouette) Color(0xFF1E293B) else MutedGold
        val blade = if (silhouette) Color(0xFF334155) else SteelLight

        // Deep hood & robe
        px(ox, oy, u, 3, 1, 5, 3, cloak)
        px(ox, oy, u, 2, 4, 6, 7, cloak)
        px(ox, oy, u, 1, 9, 8, 2, cloak)
        // Scythe shaft & curved crescent blade on right
        px(ox, oy, u, 9, 1, 1, 10, trim)
        px(ox, oy, u, 6, 0, 5, 2, blade)
        px(ox, oy, u, 5, 1, 2, 1, blade)
        if (!silhouette) {
            // Void inside hood + twin gold-crimson eyes
            px(ox, oy, u, 3, 3, 4, 2, VoidBlack)
            px(ox, oy, u, 4, 3, 1, 1, BrightGold)
            px(ox, oy, u, 6, 3, 1, 1, BrightGold)
        }
    }

    // 5. WATCHER — Floating amber eyeball ringed by dark lashes & violet iris
    private fun DrawScope.drawWatcher(
        ox: Float, oy: Float, u: Float,
        silhouette: Boolean, vulnerable: Boolean, telegraph: Boolean
    ) {
        val outer = when {
            silhouette -> Color(0xFF0F172A)
            vulnerable -> ElectricBlue
            else -> EmberAmber
        }
        val sclera = if (silhouette) Color(0xFF1E293B) else Color(0xFFFEF3C7)
        val iris = if (telegraph) CrimsonBright else WraithVioletBright

        // Floating spike tendrils around orb
        px(ox, oy, u, 5, 0, 2, 1, outer)
        px(ox, oy, u, 5, 11, 2, 1, outer)
        px(ox, oy, u, 0, 5, 1, 2, outer)
        px(ox, oy, u, 11, 5, 1, 2, outer)
        // Eyeball body
        px(ox, oy, u, 3, 2, 6, 8, outer)
        px(ox, oy, u, 2, 3, 8, 6, outer)
        if (!silhouette) {
            px(ox, oy, u, 3, 4, 6, 4, sclera)
            px(ox, oy, u, 5, 4, 2, 4, iris)
            px(ox, oy, u, 5, 5, 2, 2, VoidBlack)
            px(ox, oy, u, 5, 5, 1, 1, Color.White)
        }
    }

    // 6. EXECUTIONER — Massive wide iron juggernaut with horned grate helm & red cape
    private fun DrawScope.drawExecutioner(
        ox: Float, oy: Float, u: Float,
        silhouette: Boolean, vulnerable: Boolean, telegraph: Boolean
    ) {
        val plate = when {
            silhouette -> Color(0xFF0F172A)
            vulnerable -> ElectricBlue
            else -> SteelDark
        }
        val trim = if (silhouette) Color(0xFF1E293B) else SteelGrey
        val cape = if (telegraph) CrimsonBright else Crimson

        // Heavy horned bastion shoulders filling full cell width
        px(ox, oy, u, 1, 3, 10, 7, plate)
        px(ox, oy, u, 0, 4, 12, 4, trim)
        px(ox, oy, u, 3, 1, 6, 3, plate)
        px(ox, oy, u, 2, 0, 1, 2, SteelLight)
        px(ox, oy, u, 9, 0, 1, 2, SteelLight)
        // Massive iron boots
        px(ox, oy, u, 1, 10, 4, 2, plate)
        px(ox, oy, u, 7, 10, 4, 2, plate)
        if (!silhouette) {
            // Crimson cape hem & burning visor grate
            px(ox, oy, u, 4, 8, 4, 3, cape)
            px(ox, oy, u, 4, 2, 4, 1, cape)
            px(ox, oy, u, 5, 2, 1, 1, BrightGold)
            px(ox, oy, u, 7, 2, 1, 1, BrightGold)
        }
    }

    /**
     * Draw crisp pixel-art miniature icons for each of the 6 Relics.
     */
    fun DrawScope.drawRelicIcon(relic: RelicId, sizePx: Float) {
        val u = sizePx / 10f
        when (relic) {
            RelicId.RING_OF_PERSISTENCE -> {
                px(0f, 0f, u, 3, 2, 4, 1, BrightGold)
                px(0f, 0f, u, 2, 3, 1, 4, MutedGold)
                px(0f, 0f, u, 7, 3, 1, 4, MutedGold)
                px(0f, 0f, u, 3, 7, 4, 1, MutedGold)
                px(0f, 0f, u, 4, 1, 2, 2, ElectricBlue)
            }
            RelicId.EMBER_CRYSTAL -> {
                px(0f, 0f, u, 4, 1, 2, 2, BrightGold)
                px(0f, 0f, u, 3, 3, 4, 3, EmberAmber)
                px(0f, 0f, u, 2, 5, 6, 2, CrimsonBright)
                px(0f, 0f, u, 4, 7, 2, 2, CrimsonDark)
            }
            RelicId.BROKEN_AEGIS -> {
                px(0f, 0f, u, 2, 1, 6, 5, SteelLight)
                px(0f, 0f, u, 3, 6, 4, 2, SteelGrey)
                px(0f, 0f, u, 4, 8, 2, 1, SteelGrey)
                px(0f, 0f, u, 5, 2, 1, 5, VoidBlack)
                px(0f, 0f, u, 3, 3, 2, 2, NeonCyan)
            }
            RelicId.HEART_OF_ASH -> {
                px(0f, 0f, u, 2, 2, 2, 2, CrimsonBright)
                px(0f, 0f, u, 6, 2, 2, 2, CrimsonBright)
                px(0f, 0f, u, 1, 3, 8, 3, Crimson)
                px(0f, 0f, u, 2, 6, 6, 1, CrimsonDark)
                px(0f, 0f, u, 3, 7, 4, 1, CrimsonDark)
                px(0f, 0f, u, 4, 8, 2, 1, EmberAmber)
            }
            RelicId.WINDRUNNERS_CHARM -> {
                px(0f, 0f, u, 2, 3, 6, 1, ElectricBlue)
                px(0f, 0f, u, 1, 5, 7, 1, NeonCyan)
                px(0f, 0f, u, 3, 7, 5, 1, ElectricBlue)
                px(0f, 0f, u, 7, 2, 2, 2, BrightGold)
            }
            RelicId.SOUL_HARVESTER -> {
                px(0f, 0f, u, 2, 1, 5, 2, SteelLight)
                px(0f, 0f, u, 1, 3, 2, 2, SteelLight)
                px(0f, 0f, u, 6, 2, 1, 6, MutedGold)
                px(0f, 0f, u, 5, 8, 3, 1, BrightGold)
                px(0f, 0f, u, 3, 4, 2, 2, WraithVioletBright)
            }
        }
    }

    /**
     * Draw a retro dungeon wall tile with glowing electric-blue neon inner borders
     * matching classic Pac-Man readability with a dark-fantasy stone aesthetic.
     */
    fun DrawScope.drawWallTile(
        x: Float,
        y: Float,
        size: Float,
        openTop: Boolean,
        openBottom: Boolean,
        openLeft: Boolean,
        openRight: Boolean,
        accentColor: Color
    ) {
        drawRect(color = DeepNavy, topLeft = Offset(x, y), size = Size(size + 0.5f, size + 0.5f))
        // Subtle stone bevel inset
        drawRect(
            color = Color(0xFF131D3A),
            topLeft = Offset(x + size * 0.14f, y + size * 0.14f),
            size = Size(size * 0.72f, size * 0.72f)
        )
        val stroke = (size * 0.11f).coerceAtLeast(2f)
        if (openTop) {
            drawLine(accentColor, Offset(x, y + stroke * 0.5f), Offset(x + size, y + stroke * 0.5f), stroke)
        }
        if (openBottom) {
            drawLine(accentColor, Offset(x, y + size - stroke * 0.5f), Offset(x + size, y + size - stroke * 0.5f), stroke)
        }
        if (openLeft) {
            drawLine(accentColor, Offset(x + stroke * 0.5f, y), Offset(x + stroke * 0.5f, y + size), stroke)
        }
        if (openRight) {
            drawLine(accentColor, Offset(x + size - stroke * 0.5f, y), Offset(x + size - stroke * 0.5f, y + size), stroke)
        }
    }
}
