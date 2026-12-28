package com.simplegamegen.sudoku.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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

val NumberSlideSetup: (PuzzleFactory) -> PlaySetup<NumberSlide> = { factory ->
    PlaySetup(
        rules = "Slide the tiles into order from 1, left to right and top to bottom, with the empty square last. " +
            "Tap a tile in the same row or column as the empty square: it slides into the gap, and the tiles between " +
            "the two shift one step. Every square a tile slides counts as one move. Each board is dealt in a solvable order, " +
            "so every game can be finished.",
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
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            InfoChip("${g.moves} moves")
        }
        if (g.complete) WinBanner("Solved!")
        ZoomBox(Modifier.fillMaxWidth()) {
            BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                val side = min(maxWidth / n, 76.dp)
                Column(Modifier.background(c.surfaceAlt).border(2.dp, ink).padding(3.dp)) {
                    for (r in 0 until n) Row {
                        for (k in 0 until n) {
                            val i = r * n + k
                            val value = g.tiles[i]
                            if (value == 0) {
                                Box(Modifier.size(side))
                            } else {
                                val movable = g.canSlide(i)
                                Box(Modifier.size(side).padding(2.dp).background(if (movable) c.accentSoft else paper, MaterialTheme.shapes.small)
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
        if (!g.complete) Text("Tap a tile in the empty square's row or column to slide it into the gap.",
            style = MaterialTheme.typography.bodyMedium, color = c.muted)
    }
}
