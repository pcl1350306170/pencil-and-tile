package com.simplegamegen.sudoku.calc

import kotlin.random.Random

/** One card on the table: the sum, what it comes to, and the choices offered under it. */
data class Card(val a: Int, val b: Int, val op: Char, val answer: Int, val options: List<Int>) {
    /** The sum as the child reads it. */
    val text: String get() = "$a $op $b"
}

enum class ParkStatus { PLAYING, DONE }

/**
 * Arithmetic park: ten quick sums from one drill, tapped answer-first.
 *
 * A round is fully determined by its [seed], [mode], [pace] and how many cards have been turned
 * over, so nothing but those numbers has to be saved — and undo, replay and a rebuilt board all
 * land on the same card. The web version this came from shuffled a fresh question whenever it felt
 * like it, which no save could have caught up with.
 *
 * Answering is two steps on purpose: [pick] marks the card and leaves it face up so the child can
 * see what was tapped beside what was right, and [turn] moves on. One step would have flipped the
 * card before anyone could read it.
 */
data class ArithmeticPark(
    val seed: Long,
    val mode: Int,
    val pace: Int,
    val timed: Boolean,
    val asked: Int = 0,
    val score: Int = 0,
    val right: Int = 0,
    val streak: Int = 0,
    val bestStreak: Int = 0,
    val status: ParkStatus = ParkStatus.PLAYING,
    /** Whether the last card was hit, so the screen can flash the right colour once. */
    val lastHit: Boolean? = null,
    /** The choice tapped on the face-up card, [MISSED] for a card the clock ran out on, or null. */
    val picked: Int? = null,
) {
    init {
        require(mode in MODES.indices) { "unknown drill $mode" }
        require(pace in PACES.indices) { "unknown pace $pace" }
        require(asked in 0..QUESTIONS) { "a round asks $QUESTIONS cards" }
        require(score >= 0 && right >= 0 && right <= asked) { "points can't be negative" }
        require(streak >= 0 && bestStreak >= streak) { "the run cannot beat its own best" }
        require(score == POINTS * right) { "only a hit scores" }
        require(picked == null || picked >= MISSED) { "a marked card holds a choice or a miss" }
    }

    /** The card being answered now. */
    val card: Card get() = deal(seed, mode, pace, asked)

    /** Seconds the clock is wound to for one card on this pace. */
    val seconds: Int get() = SECONDS[pace]

    val finished: Boolean get() = asked >= QUESTIONS

    /** How the round went, in the same four bands the web page graded with. */
    val verdict: Int get() = when {
        right * 100 >= QUESTIONS * 90 -> 3
        right * 100 >= QUESTIONS * 70 -> 2
        right * 100 >= QUESTIONS * 50 -> 1
        else -> 0
    }

    /** True once a choice (or the clock) has settled the face-up card. */
    val answered: Boolean get() = picked != null

    /** Marks the tapped choice and leaves the card face up. Ignored once the card is settled. */
    fun pick(option: Int): ArithmeticPark {
        if (status != ParkStatus.PLAYING || picked != null || option !in card.options) return this
        return copy(picked = option, lastHit = option == card.answer)
    }

    /** The clock reaching zero settles the card as a miss, with no choice attached to it. */
    fun timeout(): ArithmeticPark {
        if (status != ParkStatus.PLAYING || !timed || picked != null) return this
        return copy(picked = MISSED, lastHit = false)
    }

    /** Turns the settled card over, scoring it and dealing the next. */
    fun turn(): ArithmeticPark {
        if (status != ParkStatus.PLAYING || picked == null) return this
        return advance(picked == card.answer)
    }

    private fun advance(hit: Boolean): ArithmeticPark {
        val run = if (hit) streak + 1 else 0
        val turned = asked + 1
        return copy(
            asked = turned,
            score = score + if (hit) POINTS else 0,
            right = right + if (hit) 1 else 0,
            streak = run,
            bestStreak = maxOf(bestStreak, run),
            status = if (turned >= QUESTIONS) ParkStatus.DONE else status,
            lastHit = hit,
            picked = null,
        )
    }

    companion object {
        /** Cards per round, points per hit, and the mark a timed-out card carries. */
        const val QUESTIONS = 10
        const val POINTS = 10
        const val MISSED = -1

        /** What the round drills. Order matches the home screen's sheet. */
        val MODES = listOf(
            "Times table", "Division table", "Add and subtract to 10", "Multiply and divide to 10",
            "Add and subtract to 100", "Multiply and divide to 100", "Everything mixed",
        )

        /** Pace names, easiest first: they set how many choices are printed and how long the clock runs. */
        val PACES = listOf("Gentle", "Steady", "Sharp")
        val SECONDS = listOf(14, 10, 7)
        val CHOICES = listOf(3, 4, 5)

        /** How far off a wrong choice may sit, per drill: sums to 100 need wider neighbours to tempt. */
        private val SPREADS = listOf(5, 5, 5, 5, 10, 10, 10)

        fun generate(seed: Long, mode: Int, pace: Int, timed: Boolean): ArithmeticPark {
            val game = ArithmeticPark(seed, mode, pace, timed)
            // The whole round is dealt up front, so a bad draw fails before anything is shown.
            repeat(QUESTIONS) { index ->
                val card = deal(seed, mode, pace, index)
                check(card.options.size == CHOICES[pace] && card.options.distinct().size == card.options.size) {
                    "choices must be distinct and complete"
                }
                check(card.answer in card.options && card.answer >= 0) { "the answer must be on the card" }
                check(card.a >= 0 && card.b >= 0) { "sums stay natural" }
                if (card.op == '÷') check(card.b != 0 && card.a % card.b == 0) { "division divides exactly" }
            }
            return game
        }

        /**
         * The [index]th card of a round. The sums come from [seed], [mode] and [index] alone — the
         * pace only changes how many choices are printed — so switching pace mid-round keeps the
         * same cards on the table.
         */
        fun deal(seed: Long, mode: Int, pace: Int, index: Int): Card {
            val random = Random(seed * 1_000_003L + mode * 4_099L + index * 131L)
            val sum = ask(mode, random)
            return sum.copy(options = choices(sum.answer, mode, pace, random))
        }

        /** A sum from the drill's range. Division is built backwards so it always divides clean. */
        private fun ask(mode: Int, random: Random): Card {
            var a = 0
            var b = 0
            var op = '+'
            var answer = 0
            when (mode) {
                0 -> { a = random.nextInt(1, 10); b = random.nextInt(1, 10); op = '×'; answer = a * b }
                1 -> { b = random.nextInt(1, 10); answer = random.nextInt(1, 10); a = b * answer; op = '÷' }
                2 -> if (random.nextBoolean()) {
                    a = random.nextInt(0, 10); b = random.nextInt(0, 10 - a + 1); op = '+'; answer = a + b
                } else {
                    a = random.nextInt(1, 11); b = random.nextInt(1, a + 1); op = '-'; answer = a - b
                }
                3 -> if (random.nextBoolean()) {
                    a = random.nextInt(1, 4); b = random.nextInt(1, 4); op = '×'; answer = a * b
                } else {
                    b = random.nextInt(1, 4); answer = random.nextInt(1, 4); a = b * answer; op = '÷'
                }
                4 -> if (random.nextBoolean()) {
                    a = random.nextInt(10, 100); b = random.nextInt(0, 100 - a + 1); op = '+'; answer = a + b
                } else {
                    a = random.nextInt(10, 100); b = random.nextInt(0, a + 1); op = '-'; answer = a - b
                }
                5 -> if (random.nextBoolean()) {
                    a = random.nextInt(2, 11); b = random.nextInt(2, 11)
                    if (a * b > 100) { a = random.nextInt(2, 6); b = random.nextInt(2, 6) }
                    op = '×'; answer = a * b
                } else {
                    b = random.nextInt(2, 11); answer = random.nextInt(2, 11); a = b * answer
                    if (a > 100) { b = random.nextInt(2, 6); answer = random.nextInt(2, 6); a = b * answer }
                    op = '÷'
                }
                else -> {
                    op = randomOp(random)
                    when (op) {
                        '+' -> { a = random.nextInt(1, 51); b = random.nextInt(1, 51); answer = a + b }
                        '-' -> { a = random.nextInt(1, 51); b = random.nextInt(1, a + 1); answer = a - b }
                        '×' -> { a = random.nextInt(1, 10); b = random.nextInt(1, 10); answer = a * b }
                        else -> { b = random.nextInt(1, 10); answer = random.nextInt(1, 10); a = b * answer }
                    }
                }
            }
            return Card(a, b, op, answer, emptyList())
        }

        private fun randomOp(random: Random): Char = listOf('+', '-', '×', '÷')[random.nextInt(4)]

        /**
         * The printed choices: the answer plus neighbours that are wrong, never negative, shuffled.
         * Narrow sums run out of room near zero, so a last resort steps upwards to fill the card.
         */
        private fun choices(answer: Int, mode: Int, pace: Int, random: Random): List<Int> {
            val want = CHOICES[pace]
            val spread = SPREADS[mode]
            val picked = LinkedHashSet<Int>()
            picked += answer
            var guard = 80
            while (picked.size < want && guard-- > 0) {
                val step = random.nextInt(spread * 2 + 1) - spread
                if (step != 0) {
                    val near = answer + step
                    if (near >= 0) picked += near
                }
            }
            var filler = 1
            while (picked.size < want) {
                val far = answer + filler
                if (far >= 0) picked += far
                filler++
            }
            return picked.toList().shuffled(random)
        }
    }
}

/** Versioned text save: four numbers fix the round, the rest say how far it has got. */
object ArithmeticParkCodec {
    fun encode(g: ArithmeticPark): String = listOf(
        "1", g.seed.toString(), g.mode.toString(), g.pace.toString(), if (g.timed) "1" else "0",
        g.asked.toString(), g.score.toString(), g.right.toString(),
        "${g.streak},${g.bestStreak}", g.status.name, (g.lastHit?.toString() ?: "-"),
        g.picked?.toString() ?: "-",
    ).joinToString("\n")

    fun decode(text: String): ArithmeticPark? = try {
        val lines = text.split('\n')
        require(lines.size == 12 && lines[0] == "1")
        val run = lines[8].split(',')
        require(run.size == 2)
        ArithmeticPark(
            seed = lines[1].toLong(),
            mode = lines[2].toInt(),
            pace = lines[3].toInt(),
            timed = lines[4] == "1",
            asked = lines[5].toInt(),
            score = lines[6].toInt(),
            right = lines[7].toInt(),
            streak = run[0].toInt(),
            bestStreak = run[1].toInt(),
            status = ParkStatus.valueOf(lines[9]),
            lastHit = when (lines[10]) { "true" -> true; "false" -> false; "-" -> null; else -> return null },
            picked = if (lines[11] == "-") null else lines[11].toInt(),
        )
    } catch (_: IllegalArgumentException) {
        null
    }
}
