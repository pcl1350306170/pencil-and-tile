package com.simplegamegen.sudoku.calc

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class NumberToysTest {
    @Test
    fun `taps stride harder as the number grows`() {
        assertEquals(1L, NumberTouch(value = 0).step)
        assertEquals(1L, NumberTouch(value = 99_999).step)
        assertEquals(100L, NumberTouch(value = 100_000).step)
        assertEquals(100L, NumberTouch(value = 99_999_999).step)
        assertEquals(10_000L, NumberTouch(value = 100_000_000).step)

        val one = NumberTouch(value = 99_999).up()
        assertEquals(100_000L, one.value)
        assertEquals(1, one.taps)
        assertTrue(one.lengthenedFrom(NumberTouch(value = 99_999)))
        // Six figures, so the very next tap jumps by a hundred.
        assertEquals(100_100L, one.up().value)
        assertEquals(99_900L, one.down().value)
        assertFalse(NumberTouch(value = 5).lengthenedFrom(NumberTouch(value = 4)))
    }

    @Test
    fun `the count stays between zero and the ceiling`() {
        assertEquals(0L, NumberTouch(value = 1).down().value)
        assertEquals(1, NumberTouch(value = 0).down().taps, "a blocked tap still counts as a try")
        val top = NumberTouch(value = NumberTouch.CEILING)
        assertEquals(NumberTouch.CEILING, top.up().value)
        assertThrows(IllegalArgumentException::class.java) { NumberTouch(value = -1) }
        assertThrows(IllegalArgumentException::class.java) { NumberTouch(value = NumberTouch.CEILING + 1) }
        assertThrows(IllegalArgumentException::class.java) { NumberTouch(setting = 4) }
    }

    @Test
    fun `the clock runs out and simply stops play`() {
        assertEquals(60, NumberTouch.clock(0))
        assertEquals(180, NumberTouch.clock(1))
        assertEquals(300, NumberTouch.clock(2))
        assertNull(NumberTouch.clock(3), "the last level plays with no clock")

        val timed = NumberTouch(0, 0, 0, NumberTouch.clock(0))
        assertTrue(timed.timed)
        var s = NumberTouch(0, 12, 5, 1)
        s = s.tick()
        assertEquals(0, s.secondsLeft)
        assertTrue(s.finished)
        assertEquals(s, s.tick(), "the clock never goes past zero")
        assertEquals(s, s.up(), "taps do nothing once the clock is up")

        val free = NumberTouch(3)
        assertFalse(free.timed)
        assertEquals(free, free.tick())
        assertEquals(43L, free.copy(value = 42).up().value)

        val restarted = timed.up().restart()
        assertEquals(0L, restarted.value)
        assertEquals(0, restarted.taps)
        assertEquals(60, restarted.secondsLeft)
    }

    @Test
    fun `a ticking number only moves while it runs`() {
        var tick = NumberTick(1, start = 7)
        assertEquals(1000, tick.millis)
        assertEquals(7L, tick.value)
        assertEquals(tick, tick.step(), "paused toys don't move")
        tick = tick.toggle()
        assertTrue(tick.running)
        val next = tick.step()
        assertEquals(8L, next.value)
        assertEquals(1, next.colorIndex)
        assertEquals(NumberTick.RAMP, 6)
        assertEquals(0, NumberTick(count = 6).colorIndex, "the ramp repeats every 6")
        assertEquals(0, next.withStart(20).count)
        assertEquals(20L, next.withStart(20).value)
        assertFalse(next.withStart(20).running)
        assertEquals(1, next.reset().setting)
        assertEquals(0L, next.reset().value)
        assertThrows(IllegalArgumentException::class.java) { NumberTick(setting = 4) }
        assertThrows(IllegalArgumentException::class.java) { NumberTick(start = -1) }
    }

    @Test
    fun `counting ones lays down one term at a time`() {
        val g = Accumulate(0, AccumulateMode.ONES)
        assertEquals(5, g.terms)
        assertEquals(0L, g.total)
        assertNull(g.termAt(0), "nothing is placed yet")
        var s = g.step()
        assertEquals(1L, s.total)
        assertEquals(1, s.termAt(1))
        s = s.step().step()
        assertEquals(3L, s.total)
        assertEquals(1, s.termAt(3))
        s = s.step().step()
        assertTrue(s.complete)
        assertNull(s.nextTerm)
        assertEquals(5L, s.total)
        assertEquals(s, s.step(), "a full board takes no more terms")
        assertEquals(4L, s.back().total)
    }

    @Test
    fun `adding each number matches the triangle totals`() {
        val board = Accumulate(3, AccumulateMode.RANGE)
        assertEquals(50, board.terms)
        assertEquals(15L, board.copy(shown = 5).total)
        assertEquals(1275L, board.copy(shown = 50).total)
        for (shown in 0..board.terms) {
            assertEquals(shown.toLong() * (shown + 1) / 2, board.copy(shown = shown).total, "shown $shown")
        }
        assertEquals(1, board.termAt(1))
        assertEquals(50, board.termAt(50))
        assertNull(board.termAt(51))
        assertEquals(2, board.step().termAt(2))
        // Switching mode clears the board so the demo starts clean.
        val switched = board.copy(shown = 9).with(AccumulateMode.ONES)
        assertEquals(0, switched.shown)
        assertEquals(9L, switched.copy(shown = 9).total)
        assertThrows(IllegalArgumentException::class.java) { Accumulate(setting = 4) }
        assertThrows(IllegalArgumentException::class.java) { Accumulate(setting = 0, shown = 6) }
    }

    @Test
    fun `every level has its own board size`() {
        assertEquals(listOf(5, 10, 20, 50), Accumulate.SIZES)
        assertEquals(listOf(2000, 1000, 500, 200), NumberTick.SPEEDS)
        assertEquals(listOf(60, 180, 300, 0), NumberTouch.TIMERS)
        for (setting in Accumulate.SIZES.indices) {
            val board = Accumulate(setting)
            assertEquals(Accumulate.SIZES[setting], board.terms)
            var s = board
            repeat(board.terms + 3) { s = s.step() }
            assertTrue(s.complete)
            assertEquals(board.terms.toLong() * (board.terms + 1) / 2, s.total)
        }
    }
}
