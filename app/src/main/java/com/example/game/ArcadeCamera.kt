package com.example.game

import kotlin.math.exp

/**
 * Pure rendering follow-camera keeping world coordinates untouched.
 * Zooms in on the player, interpolates smoothly with gentle lookahead,
 * clamps strictly to maze boundaries (no large empty voids), and provides
 * world-to-screen / screen-to-world transforms + visible tile bounds for culling.
 */
class ArcadeCamera(
    var visibleTilesWide: Float = 11.5f
) {
    var camX: Float = 13.5f
        private set
    var camY: Float = 5.5f
        private set

    private val followRate = 7.5f
    private val lookAheadTiles = 0.85f

    data class ViewportBounds(
        val cellSize: Float,
        val viewWidth: Float,
        val viewHeight: Float,
        val originScreenX: Float,
        val originScreenY: Float,
        val minCol: Int,
        val maxCol: Int,
        val minRow: Int,
        val maxRow: Int
    ) {
        fun worldToScreenX(wx: Float): Float = (wx + 0.5f) * cellSize - originScreenX
        fun worldToScreenY(wy: Float): Float = (wy + 0.5f) * cellSize - originScreenY
        fun screenToWorldX(sx: Float): Float = (sx + originScreenX) / cellSize - 0.5f
        fun screenToWorldY(sy: Float): Float = (sy + originScreenY) / cellSize - 0.5f
    }

    fun snapTo(worldX: Float, worldY: Float) {
        camX = worldX
        camY = worldY
    }

    fun update(
        targetX: Float,
        targetY: Float,
        facing: Direction,
        mazeWidth: Int,
        mazeHeight: Int,
        dt: Float
    ) {
        val goalX = (targetX + facing.dx * lookAheadTiles).coerceIn(0f, mazeWidth - 1f)
        val goalY = (targetY + facing.dy * lookAheadTiles * 0.7f).coerceIn(0f, mazeHeight - 1f)
        val safeDt = dt.coerceIn(0f, 0.05f)
        val factor = 1f - exp(-followRate * safeDt)
        camX += (goalX - camX) * factor
        camY += (goalY - camY) * factor
    }

    fun computeBounds(
        viewWidth: Float,
        viewHeight: Float,
        mazeWidth: Int,
        mazeHeight: Int
    ): ViewportBounds {
        val cellSize = (viewWidth / visibleTilesWide).coerceAtLeast(16f)
        val worldPixelW = mazeWidth * cellSize
        val worldPixelH = mazeHeight * cellSize

        val rawOriginX = (camX + 0.5f) * cellSize - viewWidth / 2f
        val rawOriginY = (camY + 0.5f) * cellSize - viewHeight / 2f

        // Clamp strictly to maze bounds so camera never shows empty voids outside the map
        val originX = if (worldPixelW <= viewWidth) {
            -(viewWidth - worldPixelW) / 2f
        } else {
            rawOriginX.coerceIn(0f, worldPixelW - viewWidth)
        }
        val originY = if (worldPixelH <= viewHeight) {
            -(viewHeight - worldPixelH) / 2f
        } else {
            rawOriginY.coerceIn(0f, worldPixelH - viewHeight)
        }

        // Visible tile range + 1-tile safety buffer for efficient viewport culling
        val minCol = ((originX / cellSize).toInt() - 1).coerceIn(0, mazeWidth - 1)
        val maxCol = (((originX + viewWidth) / cellSize).toInt() + 1).coerceIn(0, mazeWidth - 1)
        val minRow = ((originY / cellSize).toInt() - 1).coerceIn(0, mazeHeight - 1)
        val maxRow = (((originY + viewHeight) / cellSize).toInt() + 1).coerceIn(0, mazeHeight - 1)

        return ViewportBounds(
            cellSize = cellSize,
            viewWidth = viewWidth,
            viewHeight = viewHeight,
            originScreenX = originX,
            originScreenY = originY,
            minCol = minCol,
            maxCol = maxCol,
            minRow = minRow,
            maxRow = maxRow
        )
    }
}
