package com.simplegamegen.sudoku.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.simplegamegen.sudoku.data.Outcome
import com.simplegamegen.sudoku.data.PuzzleFactory
import com.simplegamegen.sudoku.data.Result
import com.simplegamegen.sudoku.grids.NumberSlide
import com.simplegamegen.sudoku.grids.NumberSlideRules
import com.simplegamegen.sudoku.ui.GameId
import com.simplegamegen.sudoku.ui.PlayViewModel
import com.simplegamegen.sudoku.ui.components.InfoChip
import com.simplegamegen.sudoku.ui.components.ZoomBox
import com.simplegamegen.sudoku.ui.i18n.Text
import com.simplegamegen.sudoku.ui.i18n.say
import com.simplegamegen.sudoku.ui.theme.LocalGameLook
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

val NumberSlideSetup: (PuzzleFactory) -> PlaySetup<NumberSlide> = { factory ->
    PlaySetup(
        rules = "Slide the tiles into order from 1, left to right and top to bottom, with the empty square last. " +
            "Tap or drag a tile in the same row or column as the empty square: it slides into the gap, and the tiles " +
            "between the two shift one step. Every square a tile slides counts as one move. Each board is dealt in a " +
            "solvable order, so every game can be finished.",
        settingTitle = "Board size", settings = LevelNames,
        describe = { NumberSlide.SIZES[it].let { n -> "$n×$n board · tiles 1 to ${n * n - 1}" } },
        settingOf = { it.setting }, inProgress = { !it.complete },
        subtitle = { "${LevelNames[it.setting]} · ${it.size}×${it.size} · ${it.moves} moves" },
        create = { level -> { factory.custom("numberslide:$level", { seed -> NumberSlide.generate(seed, level) },
            verify = { NumberSlideRules.solvable(it.tiles, it.size) },
            fingerprint = { it.tiles.joinToString(",") }) } },
        identity = { it.seed.toString() },
        outcome = { g -> if (g.complete) Outcome(Result.WON) else null },
    )
}

@Composable
fun NumberSlideScreen(nav: NavController, vm: PlayViewModel<NumberSlide>, factory: PuzzleFactory) {
    val look = LocalGameLook.current
    val c = look.colors
    val paper = if (look.dark) c.surfaceAlt else Color(0xFFFFFEFA)
    val ink = if (look.dark) c.text.copy(alpha = 0.92f) else Color(0xFF2A2A2E)
    val line = if (look.dark) c.outline else Color(0xFFC9C4B8)
    PlayShell(nav, vm, GameId.NUMBER_SLIDE, remember(factory) { NumberSlideSetup(factory) }) { g, _ ->
        val n = g.size
        // A drag follows the finger: the run between the gap and the held tile slides with it.
        var drag by remember { mutableStateOf<SlideDrag?>(null) }
        val density = LocalDensity.current
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            InfoChip("${g.moves} moves")
        }
        if (g.complete) WinBanner("Solved!")
        ZoomBox(Modifier.fillMaxWidth()) {
            BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                val side = min(maxWidth / n, 76.dp)
                val cell = with(density) { side.toPx() }
                val moved = drag?.let { runCells(g.gap, it.index, n) } ?: emptySet()
                val ease = rememberCoroutineScope()
                Column(Modifier.background(c.surfaceAlt).border(2.dp, ink).padding(3.dp).pointerInput(g) {
                    val pitch = size.width / n
                    detectDragGestures(
                        onDragStart = { at ->
                            val col = (at.x / pitch).toInt().coerceIn(0, n - 1)
                            val row = (at.y / pitch).toInt().coerceIn(0, n - 1)
                            val i = row * n + col
                            val gap = g.gap
                            drag = if (g.canSlide(i)) {
                                val along = i / n == gap / n
                                val toward = if (along) gap % n - col else gap / n - row
                                SlideDrag(i, along, if (toward >= 0) 1 else -1, 0f)
                            } else null
                        },
                        onDrag = { change, amount ->
                            val held = drag ?: return@detectDragGestures
                            change.consume()
                            val along = if (held.row) amount.x else amount.y
                            drag = held.copy(shift = (held.shift + along * held.dir / pitch).coerceIn(0f, 1f))
                        },
                        onDragEnd = {
                            val held = drag ?: return@detectDragGestures
                            val next = g.slide(held.index)
                            if (held.shift >= 0.45f && next != null) {
                                drag = null
                                vm.play(if (next.complete) "Solved!" else null) { it.slide(held.index) }
                            } else {
                                // Not far enough: ease the run back where it started.
                                drag = null
                                ease.launch {
                                    var rest = held.shift
                                    while (rest > 0f) {
                                        rest = (rest - 0.12f).coerceAtLeast(0f)
                                        drag = held.copy(shift = rest)
                                        delay(16)
                                    }
                                    drag = null
                                }
                            }
                        },
                        onDragCancel = { drag = null },
                    )
                }) {
                    for (r in 0 until n) Row {
                        for (k in 0 until n) {
                            val i = r * n + k
                            val value = g.tiles[i]
                            if (value == 0) {
                                Box(Modifier.size(side))
                            } else {
                                val movable = g.canSlide(i)
                                val held = if (i in moved) drag else null
                                val offset = (held?.let { it.dir * it.shift * cell } ?: 0f)
                                Box(Modifier.size(side).graphicsLayer {
                                    translationX = if (held?.row == true) offset else 0f
                                    translationY = if (held?.row == false) offset else 0f
                                }.padding(2.dp).background(if (movable) c.accentSoft else paper, MaterialTheme.shapes.small)
                                    .border(1.dp, line, MaterialTheme.shapes.small)
                                    .clickable(enabled = movable, role = Role.Button) {
                                        val next = g.slide(i) ?: return@clickable
                                        vm.play(if (next.complete) "Solved!" else null) { it.slide(i) }
                                    }
                                    .semantics { contentDescription = say("Tile $value, row ${r + 1}, column ${k + 1}" + if (movable) ", can slide" else "") },
                                    contentAlignment = Alignment.Center) {
                                    Text(value.toString(), fontSize = (side.value * (if (value > 9) 0.34f else 0.4f)).sp,
                                        fontWeight = FontWeight.Bold, color = ink)
                                }
                            }
                        }
                    }
                }
            }
        }
        if (!g.complete) Text("Tap or drag a tile in the empty square's row or column to slide it into the gap.",
            style = MaterialTheme.typography.bodyMedium, color = c.muted)
    }
}

/** One finger on one tile: which way it may travel and how far it has gone, in squares. */
private data class SlideDrag(val index: Int, val row: Boolean, val dir: Int, val shift: Float)

/** The tiles that move when the one at [index] is pushed toward the gap: the whole run between them. */
private fun runCells(gap: Int, index: Int, n: Int): Set<Int> {
    if (index / n != gap / n && index % n != gap % n) return emptySet()
    val step = if (index / n == gap / n) (if (index > gap) 1 else -1) else (if (index > gap) n else -n)
    val out = mutableSetOf<Int>()
    var i = gap
    while (i != index) {
        i += step
        out += i
    }
    return out
}
