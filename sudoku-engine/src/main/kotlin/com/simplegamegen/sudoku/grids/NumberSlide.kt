package com.simplegamegen.sudoku.grids

import com.simplegamegen.sudoku.solver.checkpoint
import kotlin.math.abs
import kotlin.random.Random

/**
 * Number slide (the classic 15-puzzle): a [size]×[size] board holding tiles 1..size²−1
 * and one empty square (0), row by row. Tap a tile in the empty square's row or column
 * to slide it into the gap: the tiles between the two shift one step and every square
 * a tile slides counts as one move.
 */
data class NumberSlide(
    val setting: Int,
    val seed: Long,
    val tiles: List<Int>,
    val moves: Int = 0,
) {
    val size: Int get() = SIZES[setting]

    init {
        require(setting in SIZES.indices && moves >= 0)
        val n = size
        require(tiles.size == n * n && tiles.sorted() == (0 until n * n).toList()) { "tiles must be 0..${n * n - 1} once each" }
        require(NumberSlideRules.solvable(tiles, n)) { "every board can be finished" }
    }

    /** True when 1..size²−1 sit in order and the gap is bottom-right. */
    val complete: Boolean get() = tiles == NumberSlideRules.finished(size)

    /** Index of the empty square. */
    val gap: Int get() = tiles.indexOf(0)

    /** True when [index] shares the gap's row or column and the board isn't finished. */
    fun canSlide(index: Int): Boolean {
        if (complete || index !in tiles.indices || index == gap) return false
        val n = size
        return index / n == gap / n || index % n == gap % n
    }

    /** Slides the tile at [index] (and the tiles between it and the gap) into the gap; null when not in line. */
    fun slide(index: Int): NumberSlide? {
        if (!canSlide(index)) return null
        val n = size
        val next = tiles.toMutableList()
        val from = gap
        val sameRow = index / n == from / n
        val step = if (sameRow) (if (index > from) 1 else -1) else (if (index > from) n else -n)
        var i = from
        while (i != index) {
            next[i] = next[i + step]
            i += step
        }
        next[index] = 0
        val slid = abs(index - from) / (if (sameRow) 1 else n)
        return copy(tiles = next, moves = moves + slid)
    }

    companion object {
        /** Board sides by level: Easy to Expert. */
        val SIZES = listOf(3, 4, 5, 6)

        fun generate(seed: Long, setting: Int): NumberSlide {
            require(setting in SIZES.indices)
            val random = Random(seed)
            val n = SIZES[setting]
            val solved = NumberSlideRules.finished(n)
            repeat(60) {
                checkpoint()
                val tiles = solved.shuffled(random).toMutableList()
                if (!NumberSlideRules.solvable(tiles, n)) {
                    // Swapping any two tiles flips the inversion parity, making the board reachable.
                    val a = tiles.indices.first { tiles[it] != 0 }
                    val b = tiles.indices.last { tiles[it] != 0 && it != a }
                    val hold = tiles[a]; tiles[a] = tiles[b]; tiles[b] = hold
                }
                val game = NumberSlide(setting, seed, tiles)
                if (!game.complete) return game
            }
            error("Couldn't build a Number slide board for setting $setting")
        }
    }
}

object NumberSlideRules {
    /** The finished board: 1..size²−1 in order, gap bottom-right. */
    fun finished(size: Int): List<Int> = (1 until size * size).toList() + 0

    /**
     * Reachability from the finished board. Odd sides need an even inversion count; even sides also
     * count the gap's row from the bottom (both counts 1-based there), and the sum must be odd.
     */
    fun solvable(tiles: List<Int>, size: Int): Boolean {
        val flat = tiles.filter { it != 0 }
        var inversions = 0
        for (i in flat.indices) for (j in i + 1 until flat.size) if (flat[i] > flat[j]) inversions++
        if (size % 2 == 1) return inversions % 2 == 0
        val gapRowFromBottom = size - tiles.indexOf(0) / size
        return (inversions + gapRowFromBottom) % 2 == 1
    }
}

object NumberSlideCodec {
    fun encode(g: NumberSlide) = listOf("1", g.setting.toString(), g.seed.toString(), g.tiles.joinToString(","), g.moves.toString()).joinToString("\n")
    fun decode(text: String): NumberSlide? = try {
        val l = text.split('\n'); require(l.size == 5 && l[0] == "1")
        NumberSlide(l[1].toInt(), l[2].toLong(), l[3].split(',').map(String::toInt), l[4].toInt())
    } catch (_: IllegalArgumentException) { null }
}
