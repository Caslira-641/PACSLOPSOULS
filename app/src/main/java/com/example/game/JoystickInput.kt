package com.example.game

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot

enum class JoystickOctant {
    NEUTRAL,
    N, NE, E, SE, S, SW, W, NW
}

data class JoystickReading(
    val octant: JoystickOctant,
    val gridDirection: Direction?,
    val normalizedX: Float,
    val normalizedY: Float
)

/**
 * Pure Kotlin virtual joystick math:
 * - Dead zone suppresses accidental micro-jitter.
 * - Full 8-direction octant detection.
 * - Smart diagonal-to-cardinal translation that preserves grid maze feel and
 *   buffers perpendicular turns cleanly around intersections.
 */
object JoystickInput {
    const val DEFAULT_DEAD_ZONE = 0.22f

    fun resolve(
        dx: Float,
        dy: Float,
        maxRadius: Float,
        deadZoneFraction: Float = DEFAULT_DEAD_ZONE,
        currentDir: Direction? = null,
        canMove: ((Direction) -> Boolean)? = null
    ): JoystickReading {
        if (maxRadius <= 0f) {
            return JoystickReading(JoystickOctant.NEUTRAL, null, 0f, 0f)
        }

        val dist = hypot(dx, dy)
        val clampedMag = (dist / maxRadius).coerceIn(0f, 1f)
        val nx = if (dist > 0f) (dx / dist) * clampedMag else 0f
        val ny = if (dist > 0f) (dy / dist) * clampedMag else 0f

        if (clampedMag < deadZoneFraction) {
            return JoystickReading(JoystickOctant.NEUTRAL, null, nx, ny)
        }

        // Angle in degrees: 0 = East, 90 = South, -90 = North, ±180 = West
        val deg = atan2(dy.toDouble(), dx.toDouble()) * 180.0 / PI
        val octant = when {
            deg in -22.5..22.5 -> JoystickOctant.E
            deg > 22.5 && deg < 67.5 -> JoystickOctant.SE
            deg in 67.5..112.5 -> JoystickOctant.S
            deg > 112.5 && deg < 157.5 -> JoystickOctant.SW
            deg >= 157.5 || deg <= -157.5 -> JoystickOctant.W
            deg > -157.5 && deg < -112.5 -> JoystickOctant.NW
            deg in -112.5..-67.5 -> JoystickOctant.N
            else -> JoystickOctant.NE
        }

        val gridDir = when (octant) {
            JoystickOctant.NEUTRAL -> null
            JoystickOctant.N -> Direction.UP
            JoystickOctant.S -> Direction.DOWN
            JoystickOctant.E -> Direction.RIGHT
            JoystickOctant.W -> Direction.LEFT
            JoystickOctant.NE -> chooseDiagonal(Direction.RIGHT, Direction.UP, abs(dx), abs(dy), currentDir, canMove)
            JoystickOctant.NW -> chooseDiagonal(Direction.LEFT, Direction.UP, abs(dx), abs(dy), currentDir, canMove)
            JoystickOctant.SE -> chooseDiagonal(Direction.RIGHT, Direction.DOWN, abs(dx), abs(dy), currentDir, canMove)
            JoystickOctant.SW -> chooseDiagonal(Direction.LEFT, Direction.DOWN, abs(dx), abs(dy), currentDir, canMove)
        }

        return JoystickReading(octant, gridDir, nx, ny)
    }

    private fun chooseDiagonal(
        horiz: Direction,
        vert: Direction,
        absX: Float,
        absY: Float,
        currentDir: Direction?,
        canMove: ((Direction) -> Boolean)?
    ): Direction {
        // When moving along one axis and tilting diagonally, buffer the perpendicular
        // turn so pushing UP-RIGHT while moving RIGHT seamlessly turns UP at corners.
        if (currentDir == horiz) {
            return if (canMove == null || canMove(vert) || !canMove(horiz)) vert else horiz
        }
        if (currentDir == vert) {
            return if (canMove == null || canMove(horiz) || !canMove(vert)) horiz else vert
        }

        if (canMove != null) {
            val hOpen = canMove(horiz)
            val vOpen = canMove(vert)
            if (hOpen && !vOpen) return horiz
            if (vOpen && !hOpen) return vert
        }

        return if (absX >= absY) horiz else vert
    }
}
