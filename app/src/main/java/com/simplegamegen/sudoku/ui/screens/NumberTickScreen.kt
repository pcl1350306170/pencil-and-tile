package com.simplegamegen.sudoku.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.simplegamegen.sudoku.calc.Calculator
import com.simplegamegen.sudoku.calc.NumberTick
import com.simplegamegen.sudoku.ui.GameId
import com.simplegamegen.sudoku.ui.components.GameScaffold
import com.simplegamegen.sudoku.ui.components.InfoChip
import com.simplegamegen.sudoku.ui.components.OptionGroup
import com.simplegamegen.sudoku.ui.i18n.Text
import com.simplegamegen.sudoku.ui.i18n.say
import com.simplegamegen.sudoku.ui.theme.LocalGameLook
import kotlinx.coroutines.delay

/** Pace names, slowest to fastest. */
private val TickSpeeds = listOf("Every 2 seconds", "Every second", "Twice a second", "Five a second")

/** Quick starting points, so a child can jump straight to big numbers. */
private val TickStarts = listOf(0L, 10L, 100L, 1000L, 1000000L)

/** Bright stops for the rainbow mode, readable on every theme. */
private val RainbowStops = listOf(
    Color(0xFFE07A2E), Color(0xFF2E86AB), Color(0xFFD4537E),
    Color(0xFF1D9E75), Color(0xFF7F77DD), Color(0xFFC62828),
)

/** Number tick: a number climbs by one on its own, for watching big numbers arrive. */
@Composable
fun NumberTickScreen(nav: NavController) {
    val c = LocalGameLook.current.colors
    var setting by rememberSaveable { mutableStateOf(1) }
    var start by rememberSaveable { mutableStateOf(0L) }
    var count by rememberSaveable { mutableStateOf(0) }
    var running by rememberSaveable { mutableStateOf(false) }
    var rainbow by rememberSaveable { mutableStateOf(true) }
    val state = NumberTick(setting, start, count, running)
    val every = state.millis.toLong()

    LaunchedEffect(running, setting) {
        while (running) {
            delay(every)
            count += 1
        }
    }

    GameScaffold(
        title = "Number tick", subtitle = "Watch the number climb", onBack = { nav.popBackStack() },
        game = GameId.NUMBER_TICK, tutorial = GameId.NUMBER_TICK, showClock = false, scroll = false,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            InfoChip(if (running) "Running" else "Paused", emphasized = running)
            InfoChip(TickSpeeds[setting])
            InfoChip("+1 each time")
        }
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            val shown = Calculator.group(state.value.toString())
            val size = minOf(maxWidth.value / (shown.length.coerceAtLeast(1) * 0.66f),
                maxHeight.value * 0.7f, 160f).coerceAtLeast(28f)
            val tint = if (rainbow) RainbowStops.getOrElse(state.colorIndex) { c.accent } else c.accent
            Text(shown, fontSize = size.sp, fontWeight = FontWeight.Bold, color = tint, maxLines = 1, softWrap = false,
                modifier = Modifier.semantics { contentDescription = say("Current number") })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = { running = !running }, modifier = Modifier.weight(2f)) {
                Text(if (running) "Pause" else "Start")
            }
            OutlinedButton(onClick = { count = 0; running = false }, modifier = Modifier.weight(1f)) { Text("Reset") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Rainbow colours", style = MaterialTheme.typography.bodyMedium, color = c.text)
            Switch(checked = rainbow, onCheckedChange = { rainbow = it })
            Text("Each number changes colour", style = MaterialTheme.typography.bodySmall, color = c.muted)
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            OptionGroup("Start at", TickStarts, start, { Calculator.group(it.toString()) },
                onSelect = { val next = state.withStart(it); start = next.start; count = next.count; running = next.running })
            OptionGroup("Speed", (0 until TickSpeeds.size).toList(), setting, { TickSpeeds[it] },
                onSelect = { setting = it })
        }
        Text("Sit back and watch the number climb, or pause it and guess what comes next.",
            style = MaterialTheme.typography.bodySmall, color = c.muted)
    }
}
