package com.simplegamegen.sudoku.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.simplegamegen.sudoku.calendar.CalendarRules
import com.simplegamegen.sudoku.calendar.CivilDate
import com.simplegamegen.sudoku.calendar.GridDay
import com.simplegamegen.sudoku.calendar.MonthGrid
import com.simplegamegen.sudoku.data.Language
import com.simplegamegen.sudoku.ui.GameId
import com.simplegamegen.sudoku.ui.components.GameScaffold
import com.simplegamegen.sudoku.ui.components.InfoChip
import com.simplegamegen.sudoku.ui.components.MessageLine
import com.simplegamegen.sudoku.ui.components.OptionGroup
import com.simplegamegen.sudoku.ui.components.SectionTitle
import com.simplegamegen.sudoku.ui.i18n.I18n
import com.simplegamegen.sudoku.ui.i18n.LocalLanguage
import com.simplegamegen.sudoku.ui.i18n.Text
import com.simplegamegen.sudoku.ui.i18n.say
import com.simplegamegen.sudoku.ui.i18n.tr
import com.simplegamegen.sudoku.ui.theme.LocalGameLook
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs

/** Year jumps, oldest side first: a thousand, a hundred, ten and one year each way. */
private val YearSteps = listOf(-1000L, -100L, -10L, -1L, 1L, 10L, 100L, 1000L)

/**
 * Perpetual calendar: the proleptic Gregorian calendar from 3000 BC to 3026, showing how far any
 * day sits from today. A tool rather than a game, so there is nothing to win.
 */
@Composable
fun CalendarScreen(nav: NavController) {
    val c = LocalGameLook.current.colors
    val language = LocalLanguage.current
    val locale = remember(language) { I18n.locale(language) }
    val today = remember { CivilDate.TODAY }
    var year by rememberSaveable { mutableStateOf(today.year) }
    var month by rememberSaveable { mutableStateOf(today.month) }
    var picked by rememberSaveable { mutableStateOf(today.days) }
    var typed by rememberSaveable { mutableStateOf("") }
    var note by remember { mutableStateOf<String?>(null) }

    val grid = MonthGrid(year, month)
    val selected = CalendarRules.civilFromDays(picked)
    val blocks = remember { MonthGrid.blocks() }

    fun shiftMonths(count: Long) {
        val next = grid.shifted(count)
        year = next.year; month = next.month; note = null
    }

    GameScaffold(
        title = "Perpetual calendar", subtitle = "3000 BC to 3026", onBack = { nav.popBackStack() },
        game = GameId.CALENDAR, tutorial = GameId.CALENDAR, showClock = false,
    ) {
        Text("Browse any month from 3000 BC to the year 3026, then tap a day to see how far it sits from today.",
            style = MaterialTheme.typography.bodySmall, color = c.muted)

        // Which month is on screen, and how to move it.
        Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(yearText(year, language), Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold, color = c.text)
                Text(Month.of(month).getDisplayName(TextStyle.FULL, locale),
                    style = MaterialTheme.typography.titleMedium, color = c.accent)
            }
            Text("Jump by years", style = MaterialTheme.typography.labelMedium, color = c.muted)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                YearSteps.forEach { step ->
                    StepChip(if (step < 0) step.toString() else "+$step", grid.canShift(step * 12),
                        describe = "${abs(step)} years", fill = true, modifier = Modifier.weight(1f)) { shiftMonths(step * 12) }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StepChip("‹", grid.canShift(-1), describe = "Previous month", fill = true, modifier = Modifier.weight(1f)) { shiftMonths(-1) }
                StepChip("Today", true, describe = "Today", fill = true, modifier = Modifier.weight(2f)) {
                    year = today.year; month = today.month; picked = today.days; note = null
                }
                StepChip("›", grid.canShift(1), describe = "Next month", fill = true, modifier = Modifier.weight(1f)) { shiftMonths(1) }
            }
        }

        // The month itself, Monday first, six rows deep.
        Panel {
            Row(Modifier.fillMaxWidth()) {
                for (day in 0 until 7) {
                    Text(DayOfWeek.of(day + 1).getDisplayName(TextStyle.SHORT, locale), Modifier.weight(1f),
                        textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium,
                        color = if (day >= 5) c.danger else c.muted)
                }
            }
            grid.cells.chunked(7).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    row.forEach { cell ->
                        DayCell(cell, cell.date.days == picked, cell.date.days == today.days, locale,
                            modifier = Modifier.weight(1f), onPick = { picked = cell.date.days })
                    }
                }
            }
        }

        // Everything the picked day tells us.
        val diff = CalendarRules.daysBetween(today, selected)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(selected.toLocalDate().format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale)),
                style = MaterialTheme.typography.titleMedium, color = c.text)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                InfoChip("Day ${selected.dayOfYear} of the year")
                InfoChip(if (selected.leap) "Leap year" else "Common year")
            }
            val distance = if (diff >= 0) "${abs(diff)} days from today" else "${abs(diff)} days ago"
            val approx = if (abs(diff) >= 366) " · about ${abs(CalendarRules.yearsBetween(today, selected))} years" else ""
            Text(distance + approx, style = MaterialTheme.typography.bodyMedium, color = c.accent)
        }

        // Or name a year outright: 66 BC and 1066 are both a tap away.
        SectionTitle("Jump to a year")
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = typed, onValueChange = { typed = it }, modifier = Modifier.weight(1f), singleLine = true,
                label = { Text("Year") }, placeholder = { Text("2026 · -44 · 44 BC", style = MaterialTheme.typography.bodySmall) },
                textStyle = MaterialTheme.typography.titleMedium,
            )
            Button(onClick = {
                val parsed = CalendarRules.parseYear(typed)
                if (parsed == null) note = "Type a year like 2026, -44 or 44 BC"
                else { year = parsed; picked = CivilDate(parsed, month, 1).days; typed = ""; note = null }
            }) { Text("Go") }
        }
        MessageLine(note)
        OptionGroup("Month", (1..12).toList(), month, { it.toString() },
            onSelect = { month = it; picked = CivilDate(year, it, 1).days })

        SectionTitle("Centuries")
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(blocks) { block ->
                StepChip("${yearText(block.first, language)} — ${yearText(block.second, language)}", true,
                    describe = "${yearText(block.first, language)} — ${yearText(block.second, language)}",
                    fill = false, modifier = Modifier) {
                    year = block.first; picked = CivilDate(block.first, month, 1).days; note = null
                }
            }
        }
    }
}

@Composable
private fun Panel(content: @Composable ColumnScope.() -> Unit) {
    val c = LocalGameLook.current.colors
    Surface(color = c.surface, shape = MaterialTheme.shapes.large, border = BorderStroke(1.dp, c.outline),
        modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

/** Era-aware year: AD years show the number, BC years show it with the language's own side. */
@Composable
private fun yearText(year: Int, language: Language): String {
    if (year >= 1) return year.toString()
    val number = 1 - year
    return when (language) {
        Language.ZH, Language.JA -> tr("BC") + number
        else -> "$number ${tr("BC")}"
    }
}

@Composable
private fun StepChip(label: String, enabled: Boolean, describe: String, fill: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = LocalGameLook.current.colors
    Surface(onClick = onClick, enabled = enabled, modifier = modifier.heightIn(min = 44.dp)
        .semantics { contentDescription = say(describe) },
        color = c.surfaceAlt, contentColor = if (enabled) c.text else c.muted,
        shape = MaterialTheme.shapes.small, border = BorderStroke(1.dp, c.outline)) {
        val inner = if (fill) Modifier.fillMaxSize() else Modifier
        Box(inner.padding(horizontal = 12.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}

@Composable
private fun DayCell(
    cell: GridDay, selected: Boolean, isToday: Boolean, locale: Locale, modifier: Modifier, onPick: () -> Unit,
) {
    val c = LocalGameLook.current.colors
    val bg = when {
        selected -> c.accent
        isToday -> c.accentSoft
        else -> Color.Transparent
    }
    val fg = when {
        selected -> c.onAccent
        !cell.inMonth -> c.muted.copy(alpha = 0.5f)
        else -> c.text
    }
    val described = cell.date.toLocalDate().format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))
    Surface(onClick = onPick, modifier = modifier.aspectRatio(1f).semantics { contentDescription = say(described) },
        color = bg, contentColor = fg, shape = MaterialTheme.shapes.small,
        border = if (isToday && !selected) BorderStroke(1.dp, c.accent) else null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(cell.date.day.toString(), style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isToday) FontWeight.Bold else null, maxLines = 1)
        }
    }
}

/** java.time only formats and names dates; the grid maths stays in the engine. */
private fun CivilDate.toLocalDate(): LocalDate = LocalDate.of(year, month, day)
