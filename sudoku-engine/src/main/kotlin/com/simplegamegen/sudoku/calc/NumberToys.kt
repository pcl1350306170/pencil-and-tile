package com.simplegamegen.sudoku.calc

/**
 * Big number touch: tap either half of the screen and the number climbs or falls. The stride
 * grows with the number itself — ones up to five digits, then hundreds, then tens of thousands —
 * so a short tap run carries you from 99,999 to six figures in one go.
 */
data class NumberTouch(
    val setting: Int = 0,
    val value: Long = 0,
    val taps: Int = 0,
    val secondsLeft: Int? = null,
) {
    init {
        require(setting in TIMERS.indices) { "unknown clock $setting" }
        require(value in 0..CEILING) { "value must fit the ceiling" }
        require(taps >= 0 && (secondsLeft == null || secondsLeft >= 0)) { "counts can't be negative" }
    }

    /** Digits in the shown number. */
    val digits: Int get() = value.toString().length

    /** What one tap moves by: bigger numbers move in bigger strides. */
    val step: Long get() = when (digits) {
        in 0..5 -> 1L
        in 6..8 -> 100L
        else -> 10_000L
    }

    val timed: Boolean get() = secondsLeft != null

    /** True once a chosen clock has run out; play simply stops instead of locking the screen. */
    val finished: Boolean get() = secondsLeft == 0

    /** Counting up to a longer number is the moment worth celebrating. */
    fun lengthenedFrom(previous: NumberTouch): Boolean = digits > previous.digits

    fun up(): NumberTouch = move(step)

    fun down(): NumberTouch = move(-step)

    private fun move(delta: Long): NumberTouch =
        if (finished) this else copy(value = (value + delta).coerceIn(0, CEILING), taps = taps + 1)

    /** One second of the clock, if there is one. */
    fun tick(): NumberTouch = when (secondsLeft) {
        null, 0 -> this
        else -> copy(secondsLeft = secondsLeft - 1)
    }

    /** Starts over from zero, with the clock of the chosen level. */
    fun restart(): NumberTouch = NumberTouch(setting, 0, 0, clock(setting))

    companion object {
        /** Clock length in seconds per level; 0 means play with no clock. */
        val TIMERS = listOf(60, 180, 300, 0)

        /** A round cap so taps can't run past what a Long holds. */
        const val CEILING = 1_000_000_000_000_000_000L

        fun clock(setting: Int): Int? = TIMERS[setting].takeIf { it > 0 }
    }
}

/** Number tick: a number climbs by one on a timer, for watching rather than winning. */
data class NumberTick(
    val setting: Int = 1,
    val start: Long = 0,
    val count: Int = 0,
    val running: Boolean = false,
) {
    init {
        require(setting in SPEEDS.indices) { "unknown speed $setting" }
        require(count >= 0 && start >= 0) { "counts can't be negative" }
    }

    val value: Long get() = start + count
    val digits: Int get() = value.toString().length

    /** Milliseconds between steps: 2, 1, 0.5 or 0.2 seconds. */
    val millis: Int get() = SPEEDS[setting]

    /** Index into the theme's colour ramp, one stop per shown number. */
    val colorIndex: Int get() = count % RAMP

    fun step(): NumberTick = if (running) copy(count = count + 1) else this

    fun toggle(): NumberTick = copy(running = !running)

    fun withStart(value: Long): NumberTick = copy(start = value.coerceAtLeast(0), count = 0, running = false)

    fun reset(): NumberTick = NumberTick(setting)

    companion object {
        /** Step interval in milliseconds per level. */
        val SPEEDS = listOf(2000, 1000, 500, 200)

        /** How many colours the rainbow walks through. */
        const val RAMP = 6
    }
}

/** How a running total grows: adding ones, or adding each number in turn. */
enum class AccumulateMode { ONES, RANGE }

/**
 * Add them up: builds a sum one term at a time so the total grows under your finger.
 * [AccumulateMode.ONES] lays down 1 + 1 + 1 … (why five lots of one is five),
 * [AccumulateMode.RANGE] lays down 1 + 2 + 3 … (the triangle numbers).
 */
data class Accumulate(
    val setting: Int = 0,
    val mode: AccumulateMode = AccumulateMode.RANGE,
    val shown: Int = 0,
) {
    init {
        require(setting in SIZES.indices) { "unknown size $setting" }
        require(shown in 0..SIZES[setting]) { "can't show more terms than the board holds" }
    }

    /** Terms on the board: 5, 10, 20 or 50 by level. */
    val terms: Int get() = SIZES[setting]
    val complete: Boolean get() = shown >= terms
    val nextTerm: Int? get() = if (complete) null else termAt(shown + 1)

    /** The sum of the terms placed so far. */
    val total: Long get() = when (mode) {
        AccumulateMode.ONES -> shown.toLong()
        AccumulateMode.RANGE -> (1L + shown) * shown / 2
    }

    /** Value of term [index] (1-based): always 1 when counting ones. */
    fun termAt(index: Int): Int? = if (index in 1..terms) {
        when (mode) { AccumulateMode.ONES -> 1; AccumulateMode.RANGE -> index }
    } else null

    fun step(): Accumulate = copy(shown = (shown + 1).coerceAtMost(terms))
    fun back(): Accumulate = copy(shown = (shown - 1).coerceAtLeast(0))
    fun reset(): Accumulate = copy(shown = 0)
    fun with(mode: AccumulateMode): Accumulate = copy(mode = mode, shown = 0)

    companion object {
        /** Term counts per level. */
        val SIZES = listOf(5, 10, 20, 50)
    }
}
