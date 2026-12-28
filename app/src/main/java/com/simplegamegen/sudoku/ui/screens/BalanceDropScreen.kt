package com.simplegamegen.sudoku.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.navigation.NavController
import com.simplegamegen.sudoku.data.Outcome
import com.simplegamegen.sudoku.data.PuzzleFactory
import com.simplegamegen.sudoku.data.Result
import com.simplegamegen.sudoku.physics.BalanceDrop
import com.simplegamegen.sudoku.physics.DropStatus
import com.simplegamegen.sudoku.ui.GameId
import com.simplegamegen.sudoku.ui.PlayViewModel
import com.simplegamegen.sudoku.ui.components.InfoChip
import com.simplegamegen.sudoku.ui.i18n.Text
import com.simplegamegen.sudoku.ui.i18n.say
import com.simplegamegen.sudoku.ui.theme.GamePalette
import com.simplegamegen.sudoku.ui.theme.LocalGameLook
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlinx.coroutines.delay

/** What each tower level is made of, shown on the new-game sheet. */
private val DropTowers = listOf("6 × 10 tower · neat blocks", "7 × 12 tower · trickier shapes", "8 × 14 tower · tall and loose")

val BalanceDropSetup: (PuzzleFactory) -> PlaySetup<BalanceDrop> = { factory ->
    PlaySetup(
        rules = "A hexagon balances on a tower of stacked blocks. Tap a block that has open air on one side to remove it: " +
            "whatever lost its support sinks a row and the hexagon rolls toward the gap. Dig a shaft all the way down to the " +
            "base without letting the hexagon roll off the side. A block is 10 points, every new layer 50 more, and coming to " +
            "rest near the centre line pays 20 extra.",
        settingTitle = "Tower", settings = listOf("Starter tower", "Tall tower", "Great tower"),
        describe = { DropTowers[it] },
        settingOf = { it.level }, inProgress = { it.status == DropStatus.PLAYING },
        subtitle = { "Layer ${it.layers} · ${it.score} points" },
        create = { level -> { factory.custom("drop:$level", { seed -> BalanceDrop.generate(seed, level) },
            verify = { it.status == DropStatus.PLAYING && it.blocks.isNotEmpty() && it.settled() == it },
            fingerprint = { b -> b.blocks.joinToString("|") { k -> k.cells.joinToString(",") { c -> "${c.row}.${c.col}" } } }) } },
        identity = { it.seed.toString() },
        outcome = { g -> when (g.status) {
            DropStatus.PLAYING -> null
            DropStatus.WON -> Outcome(Result.WON, g.score.toLong())
            DropStatus.LOST -> Outcome(Result.LOST, g.score.toLong())
        } },
    )
}

/** Balance drop: tap blocks out of a stacked tower and steer a hexagon down to the base. */
@Composable
fun BalanceDropScreen(nav: NavController, vm: PlayViewModel<BalanceDrop>, factory: PuzzleFactory) {
    val setup = remember(factory) { BalanceDropSetup(factory) }
    PlayShell(nav, vm, GameId.BALANCE_DROP, setup, scroll = false) { game, _ ->
        val look = LocalGameLook.current
        val c = look.colors
        // The move is worked out at once; the picture replays it so the fall can be seen.
        var from by remember { mutableStateOf(game) }
        var to by remember { mutableStateOf(game) }
        var progress by remember { mutableStateOf(1f) }
        LaunchedEffect(game) {
            if (game === to) return@LaunchedEffect
            if (game.seed != to.seed) {
                // A fresh tower: no reason to morph into it.
                from = game; to = game; progress = 1f
                return@LaunchedEffect
            }
            from = to
            to = game
            progress = 0f
            while (progress < 1f) {
                delay(16)
                progress = (progress + 0.08f).coerceAtMost(1f)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            InfoChip("Layer ${game.layers}")
            InfoChip("${game.score} points")
            InfoChip("${game.blocks.size} blocks left")
        }
        when (game.status) {
            DropStatus.WON -> WinBanner("The hexagon reached the base · ${game.score} points")
            DropStatus.LOST -> LoseBanner("The hexagon rolled off the tower")
            DropStatus.PLAYING -> {}
        }

        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            val rows = game.height + 1.4f
            val cell = min(maxWidth / game.width, maxHeight / rows)
            Box(Modifier.size(cell * game.width, cell * rows)
                .pointerInput(game) {
                    val side = cell.toPx()
                    detectTapGestures { at ->
                        val id = tapBlock(game, at.x, at.y, side) ?: return@detectTapGestures
                        if (id !in game.removable) return@detectTapGestures
                        val next = game.remove(id) ?: return@detectTapGestures
                        val bonus = next.lastGain - BalanceDrop.BLOCK_POINTS
                        val note = when {
                            next.status == DropStatus.WON -> "The hexagon reached the base"
                            next.status == DropStatus.LOST -> "It rolled off the tower"
                            bonus > 0 -> "+$bonus bonus"
                            else -> null
                        }
                        vm.play(note) { it.remove(id) }
                    }
                }
                .semantics { contentDescription = say("Tower of ${game.blocks.size} blocks. The hexagon is on layer ${game.layers}.") }) {
                Canvas(Modifier.fillMaxSize()) { drawTower(from, to, progress, cell.toPx(), game.removable, c, look.dark) }
            }
        }

        if (game.status == DropStatus.PLAYING) Text(
            "Tap a block with open air on one side. The outer columns keep the hexagon from rolling off.",
            style = MaterialTheme.typography.bodySmall, color = c.muted, textAlign = TextAlign.Start,
            modifier = Modifier.fillMaxWidth())
    }
}

/** A loss banner to match [WinBanner]'s celebration. */
@Composable
private fun LoseBanner(text: String) {
    val c = LocalGameLook.current.colors
    Surface(color = c.danger.copy(alpha = 0.14f), shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
        Text(text, Modifier.padding(14.dp), style = MaterialTheme.typography.titleMedium, color = c.danger)
    }
}

/** Draws one frame of the replay between [before] and [after] at fraction [t]. */
private fun DrawScope.drawTower(
    before: BalanceDrop, after: BalanceDrop, t: Float, cell: Float, removable: Set<Int>, c: GamePalette, dark: Boolean,
) {
    val ease = t * t
    val palette = listOf(c.accent, c.highlight, c.success, c.cardBack, c.boardDark, c.playerTwo)
    val ink = if (dark) 0.9f else 1f

    // The base the hexagon has to reach.
    val baseTop = after.height * cell
    drawRoundRect(c.surfaceAlt, Offset(0f, baseTop), Size(size.width, size.height - baseTop), CornerRadius(cell * 0.18f))
    drawRoundRect(c.outline, Offset(0f, baseTop), Size(size.width, size.height - baseTop),
        CornerRadius(cell * 0.18f), style = Stroke(cell * 0.045f))

    val drops = after.dropsSince(before)
    val gone = before.blocks.map { it.id }.toSet() - after.blocks.map { it.id }.toSet()

    // The tapped block fades and shrinks away.
    before.blocks.filter { it.id in gone }.forEach { block ->
        val color = palette[block.color % palette.size]
        val inset = cell * 0.1f * t
        block.cells.forEach { square ->
            drawRoundRect(color.copy(alpha = ((1f - t) * ink).coerceAtLeast(0f)),
                Offset(square.col * cell + inset, square.row * cell + inset),
                Size(cell - inset * 2f, cell - inset * 2f), CornerRadius(cell * 0.16f))
        }
    }

    // Every remaining block, lifted by the rows it has yet to sink.
    after.blocks.forEach { block ->
        val color = palette[block.color % palette.size]
        val sunk = (drops[block.id] ?: 0) * (1f - ease)
        val exposed = block.id in removable
        val fill = lerp(c.surface, color, if (exposed) 0.62f else 0.36f)
        block.cells.forEach { square ->
            val at = Offset(square.col * cell + cell * 0.05f, (square.row - sunk) * cell + cell * 0.05f)
            drawRoundRect(fill, at, Size(cell * 0.9f, cell * 0.9f), CornerRadius(cell * 0.16f))
            drawRoundRect(color.copy(alpha = if (exposed) 1f else 0.5f), at, Size(cell * 0.9f, cell * 0.9f),
                CornerRadius(cell * 0.16f), style = Stroke(cell * 0.055f))
        }
    }

    // The hexagon, rolling as it goes and tinted when it is close to an edge.
    val x = ((before.hexX + (after.hexX - before.hexX) * t) * cell).toFloat()
    val y = ((before.hexY + (after.hexY - before.hexY) * ease) * cell).toFloat()
    val risky = after.hexX < 1.4 || after.hexX > after.width - 1.4
    val tint = when {
        after.status == DropStatus.LOST -> c.danger
        after.status == DropStatus.WON -> c.success
        risky -> c.danger
        else -> c.highlight
    }
    val spin = ((after.hexX - before.hexX) * t * 3.2).toDouble()
    val hex = Path().apply {
        for (i in 0 until 6) {
            val angle = Math.toRadians(60.0 * i - 30.0) + spin
            val point = Offset(x + cell * 0.5f * cos(angle).toFloat(), y + cell * 0.5f * sin(angle).toFloat())
            if (i == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y)
        }
        close()
    }
    drawPath(hex, lerp(c.surface, tint, 0.55f))
    drawPath(hex, tint, style = Stroke(cell * 0.09f, cap = StrokeCap.Round))
}

/** The block under a tap, or null when the tap fell outside the tower. */
private fun tapBlock(game: BalanceDrop, x: Float, y: Float, cell: Float): Int? {
    val col = floor(x / cell).toInt()
    val row = floor(y / cell).toInt()
    if (row < 0 || col < 0 || row >= game.height || col >= game.width) return null
    return game.blockAt(row, col)
}
