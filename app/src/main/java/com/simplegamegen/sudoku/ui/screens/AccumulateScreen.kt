package com.simplegamegen.sudoku.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.simplegamegen.sudoku.calc.Accumulate
import com.simplegamegen.sudoku.calc.AccumulateMode
import com.simplegamegen.sudoku.ui.GameId
import com.simplegamegen.sudoku.ui.components.GameScaffold
import com.simplegamegen.sudoku.ui.components.InfoChip
import com.simplegamegen.sudoku.ui.components.OptionGroup
import com.simplegamegen.sudoku.ui.i18n.Text
import com.simplegamegen.sudoku.ui.theme.LocalGameLook

/** Board sizes by level: how many terms the sum collects. */
private val AccumSizes = listOf("5 numbers", "10 numbers", "20 numbers", "50 numbers")

/** What the two ways of adding are called on screen. */
private val AccumModes = mapOf(AccumulateMode.ONES to "Add ones", AccumulateMode.RANGE to "Add them up")

/**
 * Add them up: lays a sum out one term at a time, either 1 + 1 + 1 … (why five lots of one make
 * five) or 1 + 2 + 3 … (the triangle numbers), so the total grows under the child's finger.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccumulateScreen(nav: NavController) {
    val c = LocalGameLook.current.colors
    var setting by rememberSaveable { mutableStateOf(1) }
    var mode by rememberSaveable { mutableStateOf(AccumulateMode.RANGE.name) }
    var shown by rememberSaveable { mutableStateOf(0) }
    val state = Accumulate(setting, AccumulateMode.valueOf(mode), shown)

    fun apply(next: Accumulate) {
        setting = next.setting; mode = next.mode.name; shown = next.shown
    }

    GameScaffold(
        title = "Add them up", subtitle = "Watch a sum grow", onBack = { nav.popBackStack() },
        game = GameId.ADD_THEM_UP, tutorial = GameId.ADD_THEM_UP, showClock = false,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            InfoChip("${state.shown} of ${state.terms} added")
            InfoChip(AccumModes.getValue(state.mode))
        }
        if (state.complete) WinBanner("The total is ${state.total}")

        // The terms themselves, wrapping like the web page's counter.
        Surface(color = c.surface, shape = MaterialTheme.shapes.large, border = BorderStroke(1.dp, c.outline),
            modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("The sum so far", style = MaterialTheme.typography.labelLarge, color = c.muted)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (index in 1..state.shown) {
                        TermChip(state.termAt(index).toString(), c.accent, c.onAccent)
                        if (index < state.shown) Text("+", color = c.muted, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 2.dp, vertical = 8.dp))
                    }
                    if (state.shown == 0) Text("Nothing added yet", style = MaterialTheme.typography.bodyMedium, color = c.muted)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Total", style = MaterialTheme.typography.titleMedium, color = c.muted)
                    Text(state.total.toString(), style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold, color = c.accent)
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = { apply(state.step()) }, enabled = !state.complete,
                modifier = Modifier.weight(2f).heightIn(min = 52.dp)) { Text("Add one") }
            OutlinedButton(onClick = { apply(state.back()) }, enabled = state.shown > 0,
                modifier = Modifier.weight(1f).heightIn(min = 52.dp)) { Text("Take one back") }
        }
        TextButton(onClick = { apply(state.reset()) }, enabled = state.shown > 0, modifier = Modifier.fillMaxWidth()) { Text("Clear the sum") }

        OptionGroup("Way to add", AccumModes.keys.toList(), state.mode, { AccumModes.getValue(it) },
            onSelect = { apply(state.with(it)) })
        OptionGroup("Board size", (0 until AccumSizes.size).toList(), setting, { AccumSizes[it] },
            onSelect = { apply(Accumulate(it, state.mode)) })
        Text("Adding ones is what multiplication means; adding 1 to n is how the class counts up a staircase.",
            style = MaterialTheme.typography.bodySmall, color = c.muted)
    }
}

@Composable
private fun TermChip(label: String, bg: Color, fg: Color) {
    Surface(color = bg, contentColor = fg, shape = MaterialTheme.shapes.extraLarge) {
        Text(label, Modifier.padding(horizontal = 12.dp, vertical = 7.dp), fontWeight = FontWeight.Bold, fontSize = 17.sp)
    }
}
