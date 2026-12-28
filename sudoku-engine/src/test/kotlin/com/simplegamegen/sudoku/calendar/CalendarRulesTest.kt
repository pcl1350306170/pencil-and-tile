package com.simplegamegen.sudoku.calendar

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CalendarRulesTest {
    @Test
    fun `leap years follow the four hundred year rule`() {
        assertTrue(CalendarRules.isLeap(2000))
        assertFalse(CalendarRules.isLeap(1900))
        assertTrue(CalendarRules.isLeap(2024))
        assertFalse(CalendarRules.isLeap(2026))
        assertTrue(CalendarRules.isLeap(0), "1 BC sits in a leap year of the proleptic calendar")
        assertFalse(CalendarRules.isLeap(-45))
        assertEquals(29, CalendarRules.daysInMonth(2024, 2))
        assertEquals(28, CalendarRules.daysInMonth(2023, 2))
        assertEquals(31, CalendarRules.daysInMonth(2026, 12))
        assertEquals(30, CalendarRules.daysInMonth(2026, 9))
        assertEquals(366, CalendarRules.dayOfYear(2024, 12, 31))
        assertEquals(1, CalendarRules.dayOfYear(2026, 1, 1))
        assertEquals(60, CalendarRules.dayOfYear(2026, 3, 1))
    }

    @Test
    fun `day numbers and weekdays match the known calendar`() {
        assertEquals(0L, CalendarRules.daysFromCivil(1970, 1, 1))
        assertEquals(-1L, CalendarRules.daysFromCivil(1969, 12, 31))
        assertEquals(10957L, CalendarRules.daysFromCivil(2000, 1, 1))
        assertEquals(CivilDate(2000, 1, 1), CalendarRules.civilFromDays(10957L))

        // Thursday, Saturday and Monday respectively.
        assertEquals(4, CalendarRules.weekday(2026, 1, 1))
        assertEquals(6, CalendarRules.weekday(2000, 1, 1))
        assertEquals(1, CalendarRules.weekday(1900, 1, 1))
        assertEquals(1, CalendarRules.weekday(1, 1, 1), "proleptic 1 January of AD 1 was a Monday")
        assertEquals(6, CalendarRules.weekday(0, 1, 1), "1 BC began on a Saturday")
        assertEquals(3, CivilDate(2026, 1, 1).weekday, "the grid counts from Monday")
        assertEquals(0, CivilDate(1900, 1, 1).weekday)
    }

    @Test
    fun `day numbers round trip across eras and centuries`() {
        var year = CalendarRules.MIN_YEAR
        while (year <= CalendarRules.MAX_YEAR) {
            for (month in intArrayOf(1, 2, 7, 12)) {
                val day = CalendarRules.daysInMonth(year, month)
                val date = CivilDate(year, month, day)
                assertEquals(date, CalendarRules.civilFromDays(date.days), "$date")
            }
            year += 113
        }
        assertEquals(CivilDate(CalendarRules.MIN_YEAR, 1, 1), CalendarRules.civilFromDays(CivilDate(CalendarRules.MIN_YEAR, 1, 1).days))
    }

    @Test
    fun `a month grid starts on Monday and always fills six rows`() {
        val grid = MonthGrid(2026, 1)
        assertEquals(3, grid.lead)
        assertEquals(31, grid.days)
        assertEquals(42, grid.cells.size)
        assertEquals(CivilDate(2025, 12, 29), grid.cells.first().date)
        assertFalse(grid.cells.first().inMonth)
        assertEquals(CivilDate(2026, 1, 1), grid.cells[3].date)
        assertTrue(grid.cells[3].inMonth)
        assertTrue(grid.cells.last().date.year >= 2026)

        assertEquals(6, MonthGrid(2026, 2).lead, "February 2026 starts on a Sunday")
        assertEquals(28, MonthGrid(2026, 2).days)
        assertEquals(29, MonthGrid(2024, 2).days)
        assertEquals(1, MonthGrid(2026, 1).cells.count { it.date == CivilDate(2026, 1, 1) && it.inMonth })
        assertEquals(31, MonthGrid(2026, 1).cells.count { it.inMonth })
    }

    @Test
    fun `navigation walks months and stops at the ends of the range`() {
        assertEquals(MonthGrid(2025, 12), MonthGrid(2026, 1).shifted(-1))
        assertEquals(MonthGrid(2027, 1), MonthGrid(2026, 1).shifted(12))
        assertEquals(MonthGrid(2026, 1), MonthGrid(2025, 2).shifted(11))
        assertEquals(MonthGrid(0, 1), MonthGrid(1, 1).shifted(-12), "a year back from AD 1 lands on 1 BC")
        assertTrue(MonthGrid(2026, 1).canShift(-1))
        assertFalse(MonthGrid(CalendarRules.MIN_YEAR, 1).canShift(-1))
        assertFalse(MonthGrid(CalendarRules.MAX_YEAR, 12).canShift(1))
        assertEquals(MonthGrid(CalendarRules.MIN_YEAR, 12), MonthGrid(CalendarRules.MIN_YEAR, 1).shifted(-1))
    }

    @Test
    fun `century blocks cover the whole range`() {
        val blocks = MonthGrid.blocks()
        assertEquals(61, blocks.size)
        assertEquals(-2999 to -2900, blocks.first())
        assertEquals(-99 to 0, blocks[29])
        assertEquals(1 to 99, blocks[30])
        assertEquals(3000 to CalendarRules.MAX_YEAR, blocks.last())
        assertEquals(2000 to 2099, MonthGrid.blockOf(2026))
        assertEquals(-99 to 0, MonthGrid.blockOf(0))
        assertEquals(6026, blocks.sumOf { it.second - it.first + 1 }, "3000 BC to 3026 in all")
    }

    @Test
    fun `dates measure the gap to another date`() {
        val today = CivilDate(2026, 1, 1)
        assertEquals(31L, CalendarRules.daysBetween(today, CivilDate(2026, 2, 1)))
        assertEquals(-31L, CalendarRules.daysBetween(CivilDate(2026, 2, 1), today))
        assertEquals(CivilDate(2026, 2, 1), today.plusDays(31))
        assertEquals(today, today.plusDays(31).minusDays(31))
        assertEquals(1, CalendarRules.yearsBetween(CivilDate(2000, 2, 29), CivilDate(2001, 2, 28)))
        assertEquals(0, CalendarRules.yearsBetween(CivilDate(2000, 3, 1), CivilDate(2001, 2, 28)))
        assertEquals(-26, CalendarRules.yearsBetween(CivilDate(2026, 1, 1), CivilDate(2000, 1, 1)))
        assertEquals(2070, CalendarRules.yearsBetween(CivilDate(-44, 3, 15), CivilDate(2026, 3, 15)))
    }

    @Test
    fun `bc years read and print without a year zero`() {
        assertEquals(1, CivilDate(0, 1, 1).bc)
        assertEquals(44, CivilDate(-43, 3, 15).bc)
        assertNull(CivilDate(2026, 1, 1).bc)
        assertEquals(2026, CalendarRules.parseYear("2026"))
        assertEquals(-43, CalendarRules.parseYear("前44"))
        assertEquals(-43, CalendarRules.parseYear("公元前44"))
        assertEquals(-43, CalendarRules.parseYear("-44"))
        assertEquals(-43, CalendarRules.parseYear("44 BC"))
        assertEquals(-43, CalendarRules.parseYear("44bc"))
        assertEquals(1, CalendarRules.parseYear("1"))
        assertNull(CalendarRules.parseYear("0"))
        assertNull(CalendarRules.parseYear("3027"))
        assertNull(CalendarRules.parseYear("前3001"))
        assertNull(CalendarRules.parseYear("abc"))
        assertNull(CalendarRules.parseYear(""))
        assertEquals(2026, CalendarRules.parseYear(" 2026 "), "stray spaces are ignored")
    }

    @Test
    fun `dates refuse impossible days`() {
        assertThrows(IllegalArgumentException::class.java) { CivilDate(2023, 2, 29) }
        assertThrows(IllegalArgumentException::class.java) { CivilDate(2024, 2, 30) }
        assertThrows(IllegalArgumentException::class.java) { CivilDate(2026, 13, 1) }
        assertThrows(IllegalArgumentException::class.java) { CivilDate(2026, 4, 31) }
        assertThrows(IllegalArgumentException::class.java) { CivilDate(2026, 1, 0) }
        assertThrows(IllegalArgumentException::class.java) { MonthGrid(3027, 1) }
        assertEquals(29, CivilDate(2024, 2, 29).day)
        assertTrue(CivilDate.TODAY.year in CalendarRules.MIN_YEAR..CalendarRules.MAX_YEAR)
    }
}
