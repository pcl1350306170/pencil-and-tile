package com.simplegamegen.sudoku.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.simplegamegen.sudoku.calc.Calculator
import com.simplegamegen.sudoku.calc.NumberTouch
import com.simplegamegen.sudoku.ui.GameId
import com.simplegamegen.sudoku.ui.assets.GameIcons
import com.simplegamegen.sudoku.ui.components.GameScaffold
import com.simplegamegen.sudoku.ui.components.HeaderAction
import com.simplegamegen.sudoku.ui.components.InfoChip
import com.simplegamegen.sudoku.ui.components.MessageLine
import com.simplegamegen.sudoku.ui.components.OptionGroup
import com.simplegamegen.sudoku.ui.i18n.Text
import com.simplegamegen.sudoku.ui.i18n.say
import com.simplegamegen.sudoku.ui.theme.LocalGameLook
import kotlinx.coroutines.delay

/** Clock choices per level; the last one plays with no clock at all. */
private val TouchClocks = listOf("1 minute", "3 minutes", "5 minutes", "Untimed")

/**
 * Big number touch: tap the halves of the screen to count up or back. Each tap moves by more as
 * the number grows, so a short run carries you past 100,000 and into seven figures.
 */
@Composable
fun NumberTouchScreen(nav: NavController) {
    val c = LocalGameLook.current.colors
    var setting by rememberSaveable { mutableStateOf(0) }
    var value by rememberSaveable { mutableStateOf(0L) }
    var taps by rememberSaveable { mutableStateOf(0) }
    var secondsLeft by rememberSaveable { mutableStateOf(NumberTouch.clock(0)) }
    var seenDigits by rememberSaveable { mutableStateOf(1) }
    var cheer by remember { mutableStateOf(false) }
    val pop = remember { Animatable(1f) }
    val state = NumberTouch(setting, value, taps, secondsLeft)

    // The web page spoke when the number got big; here the number itself jumps instead.
    LaunchedEffect(state.digits) {
        if (state.digits > seenDigits) {
            cheer = true
            pop.animateTo(1.14f, tween(130))
            pop.animateTo(1f, tween(280))
        }
        seenDigits = state.digits
    }
    LaunchedEffect(cheer) {
        if (cheer) { delay(1500); cheer = false }
    }

    fun fresh(level: Int) = NumberTouch(level, 0, 0, NumberTouch.clock(level))
    fun apply(next: NumberTouch) {
        value = next.value; taps = next.taps; secondsLeft = next.secondsLeft
    }

    val clockRunning = state.timed && !state.finished
    LaunchedEffect(clockRunning, setting) {
        while (clockRunning) {
            delay(1000)
            secondsLeft = ((secondsLeft ?: 0) - 1).coerceAtLeast(0)
        }
    }

    GameScaffold(
        title = "Big number touch", onBack = { nav.popBackStack() }, game = GameId.NUMBER_TOUCH,
        tutorial = GameId.NUMBER_TOUCH, showClock = false, scroll = false,
        actions = { HeaderAction(GameIcons.Restart, "Start over") { apply(fresh(setting)) } },
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            InfoChip("${state.step} per tap")
            InfoChip("${state.taps} taps")
            if (state.timed) InfoChip(formatTime((state.secondsLeft ?: 0).toLong()), emphasized = state.finished)
        }
        if (state.finished) WinBanner("Time's up · you reached ${Calculator.group(state.value.toString())}")

        // The number itself, sized to fit whatever it grows into.
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            val shown = Calculator.group(state.value.toString())
            val size = minOf(maxWidth.value / (shown.length.coerceAtLeast(1) * 0.66f),
                maxHeight.value * 0.7f, 150f).coerceAtLeast(28f)
            Text(shown, fontSize = size.sp, fontWeight = FontWeight.Bold, color = if (cheer) c.highlight else c.text,
                maxLines = 1, softWrap = false, modifier = Modifier.graphicsLayer { scaleX = pop.value; scaleY = pop.value }
                    .semantics { contentDescription = say("Current number") })
        }
        MessageLine("Number grew a digit!".takeIf { cheer })

        // Two big halves: take away on the left, add on the right.
        Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HalfKey("−", "Take away ${state.step}", if (state.finished) c.surface else c.surfaceAlt, c.muted, Modifier.weight(1f),
                enabled = !state.finished) { apply(state.down()) }
            HalfKey("+", "Add ${state.step}", if (state.finished) c.surface else c.accentSoft, c.accent, Modifier.weight(1f),
                enabled = !state.finished) { apply(state.up()) }
        }

        Text("Tap the right half to add, the left half to take away. The bigger the number gets, the bigger each tap is.",
            style = MaterialTheme.typography.bodySmall, color = c.muted)
        OptionGroup("Clock", (0 until TouchClocks.size).toList(), setting, { TouchClocks[it] },
            onSelect = { apply(fresh(it)) })
        if (state.finished) Button(onClick = { apply(fresh(setting)) }, modifier = Modifier.fillMaxWidth()) { Text("Count again") }
        else OutlinedButton(onClick = { apply(fresh(setting)) }, modifier = Modifier.fillMaxWidth()) { Text("Start over") }
    }
}

@Composable
private fun HalfKey(symbol: String, speak: String, bg: Color, fg: Color, modifier: Modifier, enabled: Boolean, onClick: () -> Unit) {
    Surface(onClick = onClick, enabled = enabled, modifier = modifier.semantics { contentDescription = say(speak) },
        color = bg, contentColor = fg, shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.35f))) {
        Column(Modifier.fillMaxSize().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center) {
            Text(symbol, fontSize = 44.sp, fontWeight = FontWeight.Bold)
            Text(if (enabled) "Tap here" else "Time's up", style = MaterialTheme.typography.labelLarge,
                color = fg.copy(alpha = 0.8f), modifier = Modifier.padding(top = 6.dp))
        }
    }
}
