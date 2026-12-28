package com.simplegamegen.sudoku.calendar

/**
 * A proleptic Gregorian date. [year] uses astronomical numbering, where year 0 is 1 BC,
 * -1 is 2 BC and so on, so arithmetic across the era boundary stays exact.
 */
data class CivilDate(val year: Int, val month: Int, val day: Int) {
    init {
        require(year in MIN_SUPPORTED..MAX_SUPPORTED) { "year $year is out of range" }
        require(month in 1..12) { "month $month is out of range" }
        require(day in 1..CalendarRules.daysInMonth(year, month)) { "day $day doesn't exist in $year-$month" }
    }

    /** 0 = Monday through 6 = Sunday, the order the grid shows. */
    val weekday: Int get() = (CalendarRules.weekday(year, month, day) + 6) % 7

    /** 1 January is day 1. */
    val dayOfYear: Int get() = CalendarRules.dayOfYear(year, month, day)

    val leap: Boolean get() = CalendarRules.isLeap(year)

    /** Days since 1970-01-01, which is negative for earlier dates. */
    val days: Long get() = CalendarRules.daysFromCivil(year, month, day)

    /** Years before Christ: 1 BC for year 0, 44 BC for year -43; null for AD years. */
    val bc: Int? get() = if (year < 1) 1 - year else null

    fun plusDays(count: Long): CivilDate = CalendarRules.civilFromDays(days + count)
    fun minusDays(count: Long): CivilDate = plusDays(-count)

    companion object {
        val TODAY: CivilDate get() = civilFromEpoch(System.currentTimeMillis() / 86_400_000L)

        /** Civil date for a Unix day count, kept inside the years the calendar browses. */
        fun civilFromEpoch(epochDays: Long): CivilDate {
            val date = CalendarRules.civilFromDays(epochDays)
            return if (date.year > CalendarRules.MAX_YEAR) CivilDate(CalendarRules.MAX_YEAR, 12, 31)
            else if (date.year < CalendarRules.MIN_YEAR) CivilDate(CalendarRules.MIN_YEAR, 1, 1) else date
        }
    }
}

/** One date inside a month grid; [inMonth] is false for the neighbouring days shown at the ends. */
data class GridDay(val date: CivilDate, val inMonth: Boolean)

/** One month laid out on a Monday-first grid of six weeks. */
data class MonthGrid(val year: Int, val month: Int) {
    init {
        require(year in CalendarRules.MIN_YEAR..CalendarRules.MAX_YEAR) { "year $year is out of range" }
        require(month in 1..12) { "month $month is out of range" }
    }

    /** Days this month has, 28 to 31. */
    val days: Int get() = CalendarRules.daysInMonth(year, month)

    /** Grid squares before the 1st: 0 when the month starts on a Monday. */
    val lead: Int get() = (CalendarRules.weekday(year, month, 1) + 6) % 7

    /** 42 squares, so every month fills six rows. */
    val cells: List<GridDay> get() {
        val first = CivilDate(year, month, 1)
        return (0 until 42).map { i ->
            val date = first.plusDays((i - lead).toLong())
            GridDay(date, date.year == year && date.month == month)
        }
    }

    /** Month [count] months away; years outside the browsed range are clamped. */
    fun shifted(count: Long): MonthGrid {
        val total = year.toLong() * 12 + (month - 1) + count
        val y = floorDiv(total, 12L).toInt().coerceIn(CalendarRules.MIN_YEAR, CalendarRules.MAX_YEAR)
        return MonthGrid(y, (floorMod(total, 12L) + 1).toInt())
    }

    /** Whether a year sits in the browsed range, so navigation can stop at the ends. */
    fun canShift(count: Long): Boolean {
        val total = year.toLong() * 12 + (month - 1) + count
        return floorDiv(total, 12L).toInt() in CalendarRules.MIN_YEAR..CalendarRules.MAX_YEAR
    }

    companion object {
        /** Century blocks, aligned on whole centuries with one block either side of the era turn. */
        fun blocks(): List<Pair<Int, Int>> {
            val out = mutableListOf<Pair<Int, Int>>()
            var from = CalendarRules.MIN_YEAR
            while (from + 99 <= -100) { out += from to from + 99; from += 100 }
            out += -99 to 0
            out += 1 to 99
            var start = 100
            while (start <= CalendarRules.MAX_YEAR) { out += start to minOf(start + 99, CalendarRules.MAX_YEAR); start += 100 }
            return out
        }

        fun blockOf(year: Int): Pair<Int, Int> = blocks().firstOrNull { year in it.first..it.second } ?: (1 to 99)
    }
}

/** Gregorian calendar maths, valid long before the calendar was introduced in 1582. */
object CalendarRules {
    /** 3000 BC in astronomical numbering. */
    const val MIN_YEAR = -2999

    /** The far year the calendar browses up to. */
    const val MAX_YEAR = 3026

    private val MonthDays = intArrayOf(31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)

    /** Leap years every 4, except years divisible by 100, back in unless divisible by 400. */
    fun isLeap(year: Int): Boolean = year % 4 == 0 && (year % 100 != 0 || year % 400 == 0)

    fun daysInMonth(year: Int, month: Int): Int =
        if (month == 2 && isLeap(year)) 29 else MonthDays[month - 1]

    /** Days from 1970-01-01 (negative for earlier dates), after Howard Hinnant. */
    fun daysFromCivil(year: Int, month: Int, day: Int): Long {
        var y = year.toLong()
        if (month <= 2) y -= 1
        val era = floorDiv(y, 400L)
        val yoe = y - era * 400
        val mp = if (month > 2) month - 3 else month + 9
        val doy = (153L * mp + 2) / 5 + day - 1
        val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
        return era * 146097 + doe - 719468
    }

    fun civilFromDays(days: Long): CivilDate {
        val z = days + 719468
        val era = floorDiv(z, 146097L)
        val doe = z - era * 146097
        val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365
        val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
        val mp = (5 * doy + 2) / 153
        val d = doy - (153 * mp + 2) / 5 + 1
        val m = if (mp < 10) mp + 3 else mp - 9
        val y = era * 400 + yoe + (if (m <= 2) 1L else 0L)
        return CivilDate(y.toInt(), m.toInt(), d.toInt())
    }

    /** 0 = Sunday through 6 = Saturday, the raw weekday of a date. */
    fun weekday(year: Int, month: Int, day: Int): Int =
        (((daysFromCivil(year, month, day) + 4) % 7 + 7) % 7).toInt()

    fun dayOfYear(year: Int, month: Int, day: Int): Int {
        var total = day
        for (m in 1 until month) total += daysInMonth(year, m)
        return total
    }

    /** How many days [other] sits after [base]; negative when it comes earlier. */
    fun daysBetween(base: CivilDate, other: CivilDate): Long = other.days - base.days

    /** The same calendar day [years] years away, moved back when that year has no such day. */
    fun addYears(date: CivilDate, years: Int): CivilDate {
        val year = date.year + years
        val day = minOf(date.day, daysInMonth(year, date.month))
        return CivilDate(year, date.month, day)
    }

    /** Whole years between two dates, negative when [other] comes first. */
    fun yearsBetween(base: CivilDate, other: CivilDate): Int {
        val sign = if (other.days >= base.days) 1 else -1
        val from = if (sign > 0) base else other
        val to = if (sign > 0) other else base
        var years = to.year - from.year
        while (years > 0 && addYears(from, years).days > to.days) years -= 1
        while (addYears(from, years + 1).days <= to.days) years += 1
        return sign * years
    }

    /**
     * Reads a typed year: "2026", "-44", "前44", "44 BC" and "公元前44" all work.
     * Returns the astronomical year, or null when the text isn't a year in browsed range.
     */
    fun parseYear(raw: String): Int? {
        val text = raw.trim().replace(" ", "")
        if (text.isEmpty()) return null
        var beforeChrist = false
        var body = text
        when {
            body.startsWith("公元前") -> { beforeChrist = true; body = body.substring(3) }
            body.startsWith("前") -> { beforeChrist = true; body = body.substring(1) }
            body.startsWith("-") -> { beforeChrist = true; body = body.substring(1) }
            body.startsWith("bc", ignoreCase = true) -> { beforeChrist = true; body = body.substring(2) }
            body.endsWith("bc", ignoreCase = true) -> { beforeChrist = true; body = body.dropLast(2) }
        }
        if (body.isEmpty() || !body.all(Char::isDigit)) return null
        val number = body.toIntOrNull() ?: return null
        if (!beforeChrist) return number.takeIf { it in 1..MAX_YEAR }
        return (1 - number).takeIf { it in MIN_YEAR..0 }
    }
}

/** Dates stay constructible a little past the browsed range so edge months can fill their grid. */
private val MIN_SUPPORTED = -4000
private val MAX_SUPPORTED = 4000

/** Integer division rounding toward negative infinity, which Kotlin's / doesn't do. */
private fun floorDiv(value: Long, divisor: Long): Long {
    val q = value / divisor
    return if (value % divisor != 0L && (value < 0L) != (divisor < 0L)) q - 1 else q
}

private fun floorMod(value: Long, divisor: Long): Long = value - floorDiv(value, divisor) * divisor
