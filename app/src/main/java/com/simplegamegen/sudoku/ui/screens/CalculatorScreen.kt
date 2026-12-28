package com.simplegamegen.sudoku.ui.screens

import android.view.KeyEvent as NativeKeyEvent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.simplegamegen.sudoku.calc.CalcError
import com.simplegamegen.sudoku.calc.CalcOp
import com.simplegamegen.sudoku.calc.CalcState
import com.simplegamegen.sudoku.calc.Calculator
import com.simplegamegen.sudoku.ui.CalculatorViewModel
import com.simplegamegen.sudoku.ui.GameId
import com.simplegamegen.sudoku.ui.assets.GameIcons
import com.simplegamegen.sudoku.ui.components.GameScaffold
import com.simplegamegen.sudoku.ui.components.InfoChip
import com.simplegamegen.sudoku.ui.i18n.Text
import com.simplegamegen.sudoku.ui.i18n.say
import com.simplegamegen.sudoku.ui.theme.LocalGameLook
import kotlinx.coroutines.delay

private enum class KeyKind { DIGIT, FUNCTION, OPERATOR, WARNING, EQUALS }

/** A pocket calculator: four operations on exact numbers, cut to 24 significant digits. */
@Composable
fun CalculatorScreen(nav: NavController, vm: CalculatorViewModel) {
    val c = LocalGameLook.current.colors
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) { delay(1200); copied = false }
    }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    val state = vm.state
    val apply: (CalcState) -> Unit = { next -> vm.update(next); copied = false }
    val copyPlain: () -> Unit = {
        val text = vm.state.plain
        if (text.isNotEmpty()) { clipboard.setText(AnnotatedString(text)); copied = true }
    }

    GameScaffold(
        title = "Big number calculator", subtitle = "24 significant digits",
        onBack = { nav.popBackStack() }, game = GameId.CALCULATOR, tutorial = GameId.CALCULATOR, showClock = false,
        scroll = false, itemSpacing = 10.dp,
        modifier = Modifier.focusRequester(focus).focusable().onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            val code = event.nativeKeyEvent.keyCode
            if (event.isCtrlPressed && code == NativeKeyEvent.KEYCODE_C) {
                if (vm.state.plain.isNotEmpty()) copyPlain()
                return@onPreviewKeyEvent true
            }
            val s = vm.state
            val next = when (code) {
                in NativeKeyEvent.KEYCODE_0..NativeKeyEvent.KEYCODE_9 -> s.digit('0' + (code - NativeKeyEvent.KEYCODE_0))
                in NativeKeyEvent.KEYCODE_NUMPAD_0..NativeKeyEvent.KEYCODE_NUMPAD_9 -> s.digit('0' + (code - NativeKeyEvent.KEYCODE_NUMPAD_0))
                NativeKeyEvent.KEYCODE_PERIOD, NativeKeyEvent.KEYCODE_NUMPAD_DOT, NativeKeyEvent.KEYCODE_COMMA -> s.dot()
                NativeKeyEvent.KEYCODE_PLUS, NativeKeyEvent.KEYCODE_NUMPAD_ADD -> s.operator(CalcOp.ADD)
                NativeKeyEvent.KEYCODE_MINUS, NativeKeyEvent.KEYCODE_NUMPAD_SUBTRACT -> s.operator(CalcOp.SUBTRACT)
                NativeKeyEvent.KEYCODE_STAR, NativeKeyEvent.KEYCODE_NUMPAD_MULTIPLY -> s.operator(CalcOp.MULTIPLY)
                NativeKeyEvent.KEYCODE_SLASH, NativeKeyEvent.KEYCODE_NUMPAD_DIVIDE -> s.operator(CalcOp.DIVIDE)
                NativeKeyEvent.KEYCODE_ENTER, NativeKeyEvent.KEYCODE_NUMPAD_ENTER, NativeKeyEvent.KEYCODE_EQUALS -> s.equals()
                NativeKeyEvent.KEYCODE_DEL -> s.backspace()
                NativeKeyEvent.KEYCODE_FORWARD_DEL, NativeKeyEvent.KEYCODE_ESCAPE, NativeKeyEvent.KEYCODE_C -> s.clear()
                NativeKeyEvent.KEYCODE_F9 -> s.sign()
                else -> null
            } ?: return@onPreviewKeyEvent false
            apply(next)
            true
        },
    ) {
        // Display card: precision badge, copy action, expression line, value and hint.
        Surface(color = c.surface, contentColor = c.text, shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.dp, c.outline), modifier = Modifier.fillMaxWidth().weight(1f)) {
            Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { InfoChip("24 significant digits") }
                    TextButton(onClick = copyPlain, enabled = state.plain.isNotEmpty()) {
                        Icon(GameIcons.Copy, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (copied) "Copied" else "Copy result")
                    }
                }
                Text(state.expression.ifEmpty { " " }, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyLarge,
                    color = c.muted, textAlign = TextAlign.End, maxLines = 2, overflow = TextOverflow.Ellipsis)
                BoxWithConstraints(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.CenterEnd) {
                    val error = state.error
                    if (error != null) {
                        Text(if (error == CalcError.DIV0) "Can't divide by 0" else "Over the 24-digit precision limit",
                            Modifier.fillMaxWidth(), color = c.danger, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.End)
                    } else {
                        val result = state.result
                        val approx = result != null && !result.exact
                        val value = result?.value?.grouped ?: Calculator.group(state.buffer.ifEmpty { "0" })
                        val chars = value.length + if (approx) 1 else 0
                        val size = minOf(54f, maxWidth.value / (chars.coerceAtLeast(1) * 0.64f), maxHeight.value * 0.9f).coerceAtLeast(15f)
                        Row(verticalAlignment = Alignment.Bottom) {
                            if (approx) Text("≈", color = c.accent, fontSize = (size * 0.55f).sp, fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(end = 6.dp, bottom = 4.dp))
                            Text(value, color = c.text, fontSize = size.sp, fontWeight = FontWeight.Bold,
                                maxLines = 1, softWrap = false, textAlign = TextAlign.End)
                        }
                    }
                }
                val hint = when {
                    state.error != null -> "Press C to clear · ⌫ goes back to edit"
                    state.result != null -> if (state.result!!.exact) "Exact value" else "Truncated to 24 significant digits (not exact)"
                    else -> "Up to 24 significant digits"
                }
                Text(hint, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodySmall, color = c.muted, textAlign = TextAlign.End)
            }
        }

        // Keypad, laid out column by column like a real calculator; "=" spans the bottom two rows.
        val gap = 8.dp
        Row(Modifier.fillMaxWidth().weight(1.3f), horizontalArrangement = Arrangement.spacedBy(gap)) {
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(gap)) {
                CalcKey("C", "Clear", Modifier.fillMaxWidth().weight(1f), KeyKind.WARNING) { apply(vm.state.clear()) }
                for (d in "741") CalcKey(d.toString(), d.toString(), Modifier.fillMaxWidth().weight(1f)) { apply(vm.state.digit(d)) }
                CalcKey("±", "Change sign", Modifier.fillMaxWidth().weight(1f), KeyKind.FUNCTION) { apply(vm.state.sign()) }
            }
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(gap)) {
                CalcKey("⌫", "Backspace", Modifier.fillMaxWidth().weight(1f), KeyKind.FUNCTION) { apply(vm.state.backspace()) }
                for (d in "852") CalcKey(d.toString(), d.toString(), Modifier.fillMaxWidth().weight(1f)) { apply(vm.state.digit(d)) }
                CalcKey("0", "0", Modifier.fillMaxWidth().weight(1f)) { apply(vm.state.digit('0')) }
            }
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(gap)) {
                CalcKey("÷", "Divide", Modifier.fillMaxWidth().weight(1f), KeyKind.OPERATOR) { apply(vm.state.operator(CalcOp.DIVIDE)) }
                for (d in "963") CalcKey(d.toString(), d.toString(), Modifier.fillMaxWidth().weight(1f)) { apply(vm.state.digit(d)) }
                CalcKey(".", "Decimal point", Modifier.fillMaxWidth().weight(1f)) { apply(vm.state.dot()) }
            }
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(gap)) {
                CalcKey("×", "Multiply", Modifier.fillMaxWidth().weight(1f), KeyKind.OPERATOR) { apply(vm.state.operator(CalcOp.MULTIPLY)) }
                CalcKey("−", "Subtract", Modifier.fillMaxWidth().weight(1f), KeyKind.OPERATOR) { apply(vm.state.operator(CalcOp.SUBTRACT)) }
                CalcKey("+", "Add", Modifier.fillMaxWidth().weight(1f), KeyKind.OPERATOR) { apply(vm.state.operator(CalcOp.ADD)) }
                CalcKey("=", "Equals", Modifier.fillMaxWidth().weight(2f), KeyKind.EQUALS) { apply(vm.state.equals()) }
            }
        }
    }
}

@Composable
private fun CalcKey(text: String, speak: String, modifier: Modifier = Modifier, kind: KeyKind = KeyKind.DIGIT, onClick: () -> Unit) {
    val c = LocalGameLook.current.colors
    val (bg, fg, line) = when (kind) {
        KeyKind.DIGIT -> Triple(c.surface, c.text, c.outline)
        KeyKind.FUNCTION -> Triple(c.surfaceAlt, c.text, c.outline)
        KeyKind.OPERATOR -> Triple(c.accentSoft, c.accent, c.accent.copy(alpha = 0.35f))
        KeyKind.WARNING -> Triple(c.danger.copy(alpha = 0.14f).compositeOver(c.surface), c.danger, c.danger.copy(alpha = 0.35f))
        KeyKind.EQUALS -> Triple(c.accent, c.onAccent, c.accent)
    }
    Surface(onClick = onClick, modifier = modifier.semantics { contentDescription = say(speak) },
        color = bg, contentColor = fg, shape = MaterialTheme.shapes.medium, border = BorderStroke(1.dp, line)) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(text, fontSize = if (kind == KeyKind.EQUALS) 28.sp else 24.sp,
                fontWeight = if (kind == KeyKind.DIGIT) FontWeight.SemiBold else FontWeight.Bold, maxLines = 1, softWrap = false)
        }
    }
}
