package com.simplegamegen.sudoku.calc

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ArithmeticParkTest {
    private fun round(mode: Int = 0, pace: Int = 1, timed: Boolean = true, seed: Long = 7L) =
        ArithmeticPark.generate(seed, mode, pace, timed)

    @Test fun `every drill and pace deals a legal card`() {
        for (mode in ArithmeticPark.MODES.indices) {
            for (pace in ArithmeticPark.PACES.indices) {
                val game = round(mode, pace)
                for (index in 0 until ArithmeticPark.QUESTIONS) {
                    val card = ArithmeticPark.deal(1234L, mode, pace, index)
                    assertEquals(ArithmeticPark.CHOICES[pace], card.options.size, "choices $mode/$pace")
                    assertEquals(card.options.size, card.options.distinct().size, "distinct $mode/$pace")
                    assertTrue(card.answer in card.options, "answer printed $mode/$pace")
                    assertTrue(card.options.all { it >= 0 }, "no negative choices $mode/$pace")
                    assertTrue(card.answer >= 0 && card.a >= 0 && card.b >= 0)
                    assertEquals(card, ArithmeticPark.deal(1234L, mode, pace, index), "stable card")
                    assertNotNull(game)
                }
            }
        }
    }

    @Test fun `the same seed deals the same round and another seed does not`() {
        fun cards(seed: Long, mode: Int) = (0 until ArithmeticPark.QUESTIONS).map { ArithmeticPark.deal(seed, mode, 1, it) }
        assertEquals(cards(99L, 2), cards(99L, 2))
        assertEquals(cards(99L, 5), cards(99L, 5))
        // A seed that nothing reads would pass the test above, so prove the round actually moves.
        assertTrue(cards(99L, 0) != cards(100L, 0), "the seed must reach the deal")
        assertTrue(cards(99L, 0) != cards(99L, 1), "the drill must reach the deal")
    }

    @Test fun `each drill keeps its own number range`() {
        for (index in 0 until 300) {
            for (mode in ArithmeticPark.MODES.indices) {
                val card = ArithmeticPark.deal(index * 7L + mode, mode, 1, index)
                val maths = when (card.op) {
                    '+' -> card.a + card.b; '-' -> card.a - card.b
                    '×' -> card.a * card.b; else -> card.a / card.b
                }
                assertEquals(card.answer, maths, "the printed answer is right: ${card.text}")
                assertTrue(card.answer <= 100, "nothing exceeds a hundred: ${card.text}")
                assertTrue(card.answer >= 0, "nothing goes negative: ${card.text}")
                when (mode) {
                    0, 6 -> assertTrue(card.a in 1..81 && card.b in 1..50, "table factors: ${card.text}")
                    1 -> assertTrue(card.b in 1..9 && card.a in 1..81, "table divisors: ${card.text}")
                    2 -> assertTrue(card.a in 0..10 && card.b in 0..10, "inside ten: ${card.text}")
                    3 -> assertTrue(card.a in 1..9 && card.b in 1..3, "small products: ${card.text}")
                    4 -> assertTrue(card.a in 10..99 && card.b in 0..99, "two-digit sums: ${card.text}")
                    else -> assertTrue(card.b in 2..10 && card.a <= 100, "wide products: ${card.text}")
                }
            }
        }
    }

    @Test fun `a hit scores and keeps the run, a miss costs only the run`() {
        val game = round()
        val hit = game.pick(game.card.answer)
        assertEquals(ArithmeticPark.POINTS, hit.score)
        assertEquals(1, hit.right)
        assertEquals(1, hit.streak)
        assertEquals(1, hit.bestStreak)
        assertEquals(true, hit.lastHit)

        val missed = hit.pick(hit.card.let { c -> c.options.first { it != c.answer } })
        assertEquals(ArithmeticPark.POINTS, missed.score, "a miss never takes points back")
        assertEquals(1, missed.right)
        assertEquals(0, missed.streak, "the run breaks")
        assertEquals(1, missed.bestStreak, "the best run is remembered")
        assertEquals(false, missed.lastHit)
    }

    @Test fun `a round ends after ten cards and then ignores taps`() {
        var game = round()
        repeat(ArithmeticPark.QUESTIONS) { game = game.pick(game.card.answer) }
        assertEquals(ParkStatus.DONE, game.status)
        assertEquals(ArithmeticPark.QUESTIONS * ArithmeticPark.POINTS, game.score)
        assertEquals(game, game.pick(game.card.options.first()))
        assertEquals(game, game.timeout())
    }

    @Test fun `the clock only runs on a timed round`() {
        val timed = round(timed = true)
        assertEquals(ArithmeticPark.SECONDS[1], timed.seconds)
        val late = timed.timeout()
        assertEquals(1, late.asked)
        assertEquals(0, late.score)
        assertEquals(false, late.lastHit)

        val relaxed = round(timed = false)
        assertEquals(relaxed, relaxed.timeout(), "an untimed round cannot run out")
    }

    @Test fun `the verdict bands follow the share of right answers`() {
        assertEquals(3, finish(9).verdict)
        assertEquals(2, finish(7).verdict)
        assertEquals(1, finish(5).verdict)
        assertEquals(0, finish(4).verdict)
    }

    private fun finish(right: Int): ArithmeticPark {
        var game = round()
        repeat(ArithmeticPark.QUESTIONS) { index ->
            val card = game.card
            val pick = if (index < right) card.answer else card.options.first { it != card.answer }
            game = game.pick(pick)
        }
        return game
    }

    @Test fun `codec round trips and rejects broken saves`() {
        val played = round(mode = 4, pace = 2, timed = false).pick(round(mode = 4, pace = 2).card.answer)
        assertEquals(played, ArithmeticParkCodec.decode(ArithmeticParkCodec.encode(played)))
        val done = finish(7)
        assertEquals(done, ArithmeticParkCodec.decode(ArithmeticParkCodec.encode(done)))
        val fresh = round()
        assertEquals(fresh, ArithmeticParkCodec.decode(ArithmeticParkCodec.encode(fresh)))
        assertFalse(ArithmeticParkCodec.encode(fresh).isEmpty())

        val text = ArithmeticParkCodec.encode(fresh)
        assertNull(ArithmeticParkCodec.decode("nonsense"))
        assertNull(ArithmeticParkCodec.decode(text.replaceFirst("\n0\n", "\n7\n")))   // unknown drill
        assertNull(ArithmeticParkCodec.decode(text.replace("PLAYING", "WON")))
        assertNull(ArithmeticParkCodec.decode(text.replaceFirst("^1".toRegex(), "2")))
        assertNull(ArithmeticParkCodec.decode(text.split('\n').dropLast(1).joinToString("\n")))
        // Only a card that has been answered carries a hit flag to corrupt.
        val answered = ArithmeticParkCodec.encode(round().pick(round().card.answer))
        assertNull(ArithmeticParkCodec.decode(answered.replace("\ntrue", "\nmaybe")))
        assertEquals(1, round().pick(round().card.answer).asked, "the flag needs an answered round")
    }
}
