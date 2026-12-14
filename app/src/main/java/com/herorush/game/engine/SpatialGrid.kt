package com.herorush.game.engine

import kotlin.math.ceil
import kotlin.math.floor

/**
 * Uniform grid rebuilt every step. Entries are stored in flat IntArrays (linked lists per cell),
 * so a rebuild allocates nothing. Bodies are inserted into every cell their (padded) bounds touch,
 * which means a point query only has to look at one cell.
 */
class SpatialGrid(
    private val width: Float,
    height: Float,
    private val cellSize: Float,
    /** Space above y=0 that is still indexed (enemies spawn above the screen). */
    private val padTop: Float,
    maxEntries: Int,
) {
    private val cols = ceil(width / cellSize).toInt()
    private val rows = ceil((height + padTop) / cellSize).toInt() + 1
    private val heads = IntArray(cols * rows) { -1 }
    private val nextEntry = IntArray(maxEntries)
    private val values = IntArray(maxEntries)
    private var count = 0

    fun clear() {
        heads.fill(-1)
        count = 0
    }

    fun insert(value: Int, x: Float, y: Float, radius: Float) {
        val c0 = col(x - radius)
        val c1 = col(x + radius)
        val r0 = row(y - radius)
        val r1 = row(y + radius)
        for (r in r0..r1) {
            for (c in c0..c1) {
                if (count >= values.size) return
                val cell = r * cols + c
                values[count] = value
                nextEntry[count] = heads[cell]
                heads[cell] = count
                count++
            }
        }
    }

    /** Cell index containing the point, or -1 if outside the grid. */
    fun cellAt(x: Float, y: Float): Int {
        val c = floor(x / cellSize).toInt()
        val r = floor((y + padTop) / cellSize).toInt()
        if (c < 0 || c >= cols || r < 0 || r >= rows) return -1
        return r * cols + c
    }

    fun first(cell: Int): Int = if (cell < 0) -1 else heads[cell]
    fun next(entry: Int): Int = nextEntry[entry]
    fun value(entry: Int): Int = values[entry]

    private fun col(x: Float) = floor(x / cellSize).toInt().coerceIn(0, cols - 1)
    private fun row(y: Float) = floor((y + padTop) / cellSize).toInt().coerceIn(0, rows - 1)
}
