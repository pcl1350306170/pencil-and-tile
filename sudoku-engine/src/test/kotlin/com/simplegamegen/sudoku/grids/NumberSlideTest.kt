package com.simplegamegen.sudoku.grids

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class NumberSlideTest {
    @Test
    fun `generated boards are solvable, unfinished and repeatable`() {
        for (setting in NumberSlide.SIZES.indices) {
            val game = NumberSlide.generate(setting + 3L, setting)
            val n = NumberSlide.SIZES[setting]
            assertFalse(game.complete, "setting $setting")
            assertTrue(NumberSlideRules.solvable(game.tiles, n), "setting $setting")
            assertEquals((0 until n * n).toList(), game.tiles.sorted(), "setting $setting")
            assertEquals(0, game.moves)
            assertEquals(game, NumberSlide.generate(setting + 3L, setting))
        }
    }

    @Test
    fun `a tap slides a whole run and counts every square`() {
        // Gap at row 2, column 0: tapping 8 slides 7 and 8 left by one.
        val start = NumberSlide(0, 1L, listOf(1, 2, 3, 4, 5, 6, 0, 7, 8))
        assertEquals(6, start.gap)
        val slid = start.slide(8)!!
        assertEquals(listOf(1, 2, 3, 4, 5, 6, 7, 8, 0), slid.tiles)
        assertEquals(2, slid.moves)
        assertTrue(slid.complete)
        assertNull(slid.slide(0), "finished boards ignore taps")
    }

    @Test
    fun `only tiles in the gap's row or column can slide`() {
        // Gap at row 2, column 1.
        val game = NumberSlide(0, 1L, listOf(1, 2, 3, 4, 5, 6, 7, 0, 8))
        assertNull(game.slide(0), "off the gap's row and column")
        assertNull(game.slide(7), "the gap itself")
        assertNull(game.slide(99), "outside the board")
        val up = game.slide(4)!!
        assertEquals(listOf(1, 2, 3, 4, 0, 6, 7, 5, 8), up.tiles)
        assertEquals(1, up.moves)
        val right = game.slide(8)!!
        assertEquals(listOf(1, 2, 3, 4, 5, 6, 7, 8, 0), right.tiles)
        assertTrue(right.complete)
    }

    @Test
    fun `parity separates solvable from unreachable boards`() {
        assertEquals(listOf(1, 2, 3, 4, 5, 6, 7, 8, 0), NumberSlideRules.finished(3))
        // Odd side: an even inversion count. Swapping two tiles breaks it.
        assertTrue(NumberSlideRules.solvable(listOf(1, 2, 3, 4, 5, 6, 7, 0, 8), 3))
        assertFalse(NumberSlideRules.solvable(listOf(1, 2, 3, 4, 5, 6, 8, 7, 0), 3))
        // Even side: inversions plus the gap's row from the bottom must be odd.
        assertTrue(NumberSlideRules.solvable(NumberSlideRules.finished(4), 4))
        val flipped = NumberSlideRules.finished(4).toMutableList().also { val last = it[14]; it[14] = it[13]; it[13] = last }
        assertFalse(NumberSlideRules.solvable(flipped, 4))
        // One legal slide away from the finished 4×4 board is reachable, and sliding back finishes it.
        val oneStep = NumberSlide(1, 1L, listOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 0, 13, 14, 15, 12))
        assertTrue(NumberSlideRules.solvable(oneStep.tiles, 4))
        assertTrue(oneStep.slide(15)!!.complete)
        assertThrows(IllegalArgumentException::class.java) { NumberSlide(0, 1L, listOf(1, 2, 3, 4, 5, 6, 8, 7, 0)) }
    }

    @Test
    fun `codec round trips and rejects broken saves`() {
        val game = NumberSlide.generate(42L, 2)
        val text = NumberSlideCodec.encode(game)
        assertEquals(game, NumberSlideCodec.decode(text))
        assertNull(NumberSlideCodec.decode("bogus"))
        assertNull(NumberSlideCodec.decode(text.replaceFirst("1\n", "2\n")))
        assertNull(NumberSlideCodec.decode("1\n0\n7\n1,2,3,4,5,6,8,7,0\n0"), "unreachable boards are refused")
        assertNull(NumberSlideCodec.decode("1\n0\n7\n1,2,3,4,5,6,7,8,99\n0"), "unknown tiles are refused")
    }
}
