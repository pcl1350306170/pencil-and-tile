package com.simplegamegen.sudoku.calc

import org.junit.jupiter.api.Assertions.assertEquals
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

    @Test fun `changing the pace keeps the same sums on the table`() {
        for (mode in ArithmeticPark.MODES.indices) {
            for (index in 0 until ArithmeticPark.QUESTIONS) {
                val gentle = ArithmeticPark.deal(4_242L, mode, 0, index)
                val sharp = ArithmeticPark.deal(4_242L, mode, 2, index)
                assertEquals(gentle.a to gentle.b to gentle.op, sharp.a to sharp.b to sharp.op, "same card $mode/$index")
                assertEquals(gentle.answer, sharp.answer)
                assertEquals(3, gentle.options.size, "a gentler pace prints fewer choices")
                assertEquals(5, sharp.options.size)
            }
        }
    }

    @Test fun `a tap marks the card and turning it scores`() {
        val game = round()
        val card = game.card
        val marked = game.pick(card.answer)
        assertEquals(card.answer, marked.picked)
        assertEquals(0, marked.asked, "the card stays face up")
        assertEquals(0, marked.score, "nothing scores until the card turns")
        assertEquals(true, marked.lastHit)
        assertEquals(marked, marked.pick(card.options.first { it != card.answer }), "a settled card ignores a second tap")

        val turned = marked.turn()
        assertEquals(1, turned.asked)
        assertEquals(ArithmeticPark.POINTS, turned.score)
        assertEquals(1, turned.right)
        assertEquals(1, turned.streak)
        assertEquals(1, turned.bestStreak)
        assertNull(turned.picked, "the next card comes up blank")

        val missed = turned.pick(turned.card.let { c -> c.options.first { it != c.answer } }).turn()
        assertEquals(ArithmeticPark.POINTS, missed.score, "a miss never takes points back")
        assertEquals(1, missed.right)
        assertEquals(0, missed.streak, "the run breaks")
        assertEquals(1, missed.bestStreak, "the best run is remembered")
    }

    @Test fun `an untouched card cannot be turned`() {
        val game = round()
        assertEquals(game, game.turn())
        assertEquals(game, game.pick(999_999), "a choice that is not printed is ignored")
    }

    @Test fun `a round ends after ten cards and then ignores taps`() {
        var game = round()
        repeat(ArithmeticPark.QUESTIONS) { game = game.pick(game.card.answer).turn() }
        assertEquals(ParkStatus.DONE, game.status)
        assertEquals(ArithmeticPark.QUESTIONS * ArithmeticPark.POINTS, game.score)
        assertEquals(game, game.pick(game.card.options.first()))
        assertEquals(game, game.turn())
        assertEquals(game, game.timeout())
    }

    @Test fun `the clock marks a miss and only runs on a timed round`() {
        val timed = round(timed = true)
        assertEquals(ArithmeticPark.SECONDS[1], timed.seconds)
        val late = timed.timeout()
        assertEquals(ArithmeticPark.MISSED, late.picked)
        assertEquals(false, late.lastHit)
        assertEquals(0, late.asked, "the card still has to be turned over")
        val turned = late.turn()
        assertEquals(1, turned.asked)
        assertEquals(0, turned.score)
        assertEquals(late, timed.timeout(), "marking the same card twice changes nothing")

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
            game = game.pick(pick).turn()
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
        // A face-up card has to survive a restart, or the child loses the answer they just gave.
        val marked = fresh.pick(fresh.card.answer)
        assertEquals(marked, ArithmeticParkCodec.decode(ArithmeticParkCodec.encode(marked)))

        val text = ArithmeticParkCodec.encode(fresh)
        assertNull(ArithmeticParkCodec.decode("nonsense"))
        assertNull(ArithmeticParkCodec.decode(text.replaceFirst("\n0\n", "\n7\n")))   // unknown drill
        assertNull(ArithmeticParkCodec.decode(text.replace("PLAYING", "WON")))
        assertNull(ArithmeticParkCodec.decode(text.replaceFirst("^1".toRegex(), "2")))
        assertNull(ArithmeticParkCodec.decode(text.split('\n').dropLast(1).joinToString("\n")))
        // Only a card that has been answered carries a hit flag to corrupt.
        val game = round()
        val flagged = game.pick(game.card.answer)
        assertNotNull(flagged.picked)
        assertNull(ArithmeticParkCodec.decode(ArithmeticParkCodec.encode(flagged).replace("\ntrue", "\nmaybe")))
    }
}
