package com.simplegamegen.sudoku.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.navigation.NavController
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.simplegamegen.sudoku.SudokuApp
import com.simplegamegen.sudoku.data.Outcome
import com.simplegamegen.sudoku.data.PuzzleFactory
import com.simplegamegen.sudoku.data.Result
import com.simplegamegen.sudoku.physics.BalanceDrop
import com.simplegamegen.sudoku.physics.BalanceDrop.Topple
import com.simplegamegen.sudoku.physics.Block
import com.simplegamegen.sudoku.physics.Cell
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
import kotlin.random.Random
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map

/** What each tower level is made of, shown on the new-game sheet. */
private val DropTowers = listOf("6 × 10 tower · neat blocks", "7 × 12 tower · trickier shapes", "8 × 14 tower · tall and loose")

/** The block bands, warm at the top and cooling towards the base, all from the game's own palette. */
private fun bandColors(c: GamePalette) =
    listOf(c.highlight, c.accent, c.success, c.cardBack, c.playerTwo, c.boardDark)

val BalanceDropSetup: (PuzzleFactory) -> PlaySetup<BalanceDrop> = { factory ->
    PlaySetup(
        rules = "A hexagon balances on a tower of stacked blocks. Tap a block that has open air on one side to remove it: " +
            "whatever lost its support sinks a row, topples off its corner into the gap, and the hexagon rolls toward the hole. " +
            "Dig a shaft all the way down to the base to clear the stage, then a taller tower is dealt and your points carry " +
            "over. The run only ends when the hexagon rolls off the side. A block is 10 points, every new layer 50 more, " +
            "coming to rest near the centre line pays 20 extra, and clearing a stage pays 100.",
        settingTitle = "Tower", settings = listOf("Starter tower", "Tall tower", "Great tower"),
        describe = { DropTowers[it] },
        settingOf = { it.level }, inProgress = { it.status != DropStatus.LOST },
        subtitle = { "Stage ${it.stage} · ${it.total} points" },
        create = { level -> { factory.custom("drop:$level", { seed -> BalanceDrop.generate(seed, level) },
            verify = { it.status == DropStatus.PLAYING && it.blocks.isNotEmpty() && it.settled() == it },
            fingerprint = { b -> b.blocks.joinToString("|") { k -> k.cells.joinToString(",") { c -> "${c.row}.${c.col}" } } }) } },
        identity = { it.seed.toString() },
        outcome = { g -> when (g.status) {
            DropStatus.PLAYING, DropStatus.CLEARED -> null
            DropStatus.LOST -> Outcome(Result.LOST, g.total.toLong())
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
        val palette = bandColors(c)
        // The cues live on the app so they are opened once, and honour the appearance setting.
        val app = LocalContext.current.applicationContext as SudokuApp
        val sounds = app.dropSounds
        val soundOn by app.appearance.settings.map { it.soundOn }.collectAsStateWithLifecycle(true)
        // The move is worked out at once; the picture replays it so the fall can be seen.
        var from by remember { mutableStateOf(game) }
        var to by remember { mutableStateOf(game) }
        var progress by remember { mutableStateOf(1f) }
        var shards by remember { mutableStateOf<List<Shard>>(emptyList()) }
        var tips by remember { mutableStateOf<Map<Int, Topple>>(emptyMap()) }
        var pop by remember { mutableStateOf<Pop?>(null) }
        // Blocks the held finger would send off, wobbling as long as it stays down.
        var preview by remember { mutableStateOf(emptySet<Int>()) }
        var wobble by remember { mutableStateOf(0) }
        LaunchedEffect(game) {
            if (game === to) return@LaunchedEffect
            if (game.seed != to.seed) {
                // A fresh tower: no reason to morph into it.
                from = game; to = game; progress = 1f; shards = emptyList(); preview = emptySet()
                tips = emptyMap(); pop = null
                if (soundOn) sounds.dealt()
                return@LaunchedEffect
            }
            from = to
            to = game
            progress = 0f
            preview = emptySet()
            tips = game.topplesSince(from)
            // A collapse that topples or drops several rows gets more time, so the turn reads.
            val slow = tips.isNotEmpty() || (game.dropsSince(from).values.maxOrNull() ?: 0) > 1
            val step = if (slow) 0.032f else 0.052f
            while (progress < 1f) {
                delay(16)
                progress = (progress + step).coerceAtMost(1f)
            }
        }
        LaunchedEffect(preview) {
            while (preview.isNotEmpty()) {
                delay(40)
                wobble++
            }
        }
        // A clear is not the end: once the tower has finished settling, deal the next one.
        LaunchedEffect(game) {
            if (game.status != DropStatus.CLEARED) return@LaunchedEffect
            while (progress < 1f) delay(16)
            // The fanfare lands when the tower has come to rest, not on the tap that won it.
            if (soundOn) sounds.cleared()
            delay(1500)
            vm.play(null) { if (it.status == DropStatus.CLEARED) it.nextStage() else null }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            InfoChip("Stage ${game.stage}")
            InfoChip("${game.total} points")
            // Counted in squares, because a block that topples with no room to turn breaks apart.
            InfoChip("${game.blocks.sumOf { it.cells.size }} squares left")
        }
        when (game.status) {
            DropStatus.CLEARED -> WinBanner(
                "Stage ${game.stage} cleared · +${game.score + BalanceDrop.CLEAR_POINTS} · on to stage ${game.stage + 1}")
            DropStatus.LOST -> LoseBanner(
                "The hexagon rolled off at stage ${game.stage} · ${game.total} points")
            DropStatus.PLAYING -> {}
        }

        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            val rows = game.height + 1.9f
            val cell = min(maxWidth / game.width, maxHeight / rows)
            Box(Modifier.size(min(maxWidth, cell * game.width), min(maxHeight, cell * rows))
                .pointerInput(game) {
                    val side = cell.toPx()
                    detectTapGestures(
                        onPress = { at ->
                            val id = tapBlock(game, at.x, at.y, side)
                            // The last collapse has to finish first, so each tap can be watched.
                            if (id != null && progress >= 1f && id in game.removable) {
                                preview = game.wouldFall(id).keys.toSet()
                                // A press that never turns into a tap drops the warning again.
                                awaitRelease()
                                preview = emptySet()
                            }
                        },
                        onTap = { at ->
                            if (progress < 1f) return@detectTapGestures
                            val id = tapBlock(game, at.x, at.y, side) ?: return@detectTapGestures
                            if (id !in game.removable) return@detectTapGestures
                            val next = game.remove(id) ?: return@detectTapGestures
                            val tapped = game.blocks.firstOrNull { it.id == id }
                            if (tapped != null) {
                                shards = shardsOf(tapped, palette[tapped.color % palette.size])
                                // Deeper layers ring higher, so a long descent does not hammer one note.
                                if (soundOn) sounds.smash(tapped.cells.size, game.layers)
                            }
                            pop = Pop("+${next.lastGain}", at.x / side, at.y / side)
                            val bonus = next.lastGain - BalanceDrop.BLOCK_POINTS
                            val note = when {
                                next.status == DropStatus.CLEARED -> "Stage ${next.stage} cleared"
                                next.status == DropStatus.LOST -> "It rolled off the tower"
                                bonus > 0 -> "+$bonus bonus"
                                else -> null
                            }
                            vm.play(note) { it.remove(id) }
                        },
                    )
                }
                .semantics { contentDescription = say("Tower of ${game.blocks.size} blocks. The hexagon is on layer ${game.layers}.") }) {
                Canvas(Modifier.fillMaxSize()) {
                    drawTower(from, to, progress, cell.toPx(), game.removable, preview, wobble, shards, tips, c, look.dark)
                }
                // The points a tap earned, floating up off the block it came from.
                pop?.let { p ->
                    val rise = remember(p) { Animatable(0f) }
                    LaunchedEffect(p) {
                        rise.animateTo(1f, tween(760))
                        if (pop === p) pop = null
                    }
                    Text(p.text, color = c.success, fontWeight = FontWeight.Bold, maxLines = 1,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.align(Alignment.TopStart)
                            .offset(x = cell * p.gx - 22.dp, y = cell * p.gy - 10.dp - 30.dp * rise.value)
                            .graphicsLayer { alpha = 1f - rise.value * rise.value })
                }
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

/** A score that floats off the block the finger tapped, in grid units. */
private class Pop(val text: String, val gx: Float, val gy: Float)

/** One fragment of a smashed block, in square units, carried along by the replay clock. */
private class Shard(val x: Float, val y: Float, val vx: Float, val vy: Float, val size: Float, val spin: Float, val color: Color)

/** Four bits per square, flung sideways and thrown upward so gravity can bring them back down. */
private fun shardsOf(block: Block, color: Color): List<Shard> {
    val random = Random(block.id * 977L + block.cells.size)
    return block.cells.flatMap { cell ->
        (0 until 4).map { k ->
            val angle = Math.toRadians(45.0 + 90.0 * k + random.nextDouble() * 40.0 - 20.0)
            val speed = 0.5 + random.nextDouble() * 0.8
            Shard(
                x = cell.col + 0.5f + (random.nextFloat() - 0.5f) * 0.4f,
                y = cell.row + 0.5f + (random.nextFloat() - 0.5f) * 0.4f,
                vx = (cos(angle) * speed).toFloat(),
                vy = (sin(angle) * speed).toFloat() - 0.75f,
                size = 0.11f + random.nextFloat() * 0.13f,
                spin = (random.nextFloat() - 0.5f) * 3f,
                color = if (k == 0) color.copy(alpha = 0.55f) else color,
            )
        }
    }
}

/**
 * Draws one frame of the replay between [before] and [after] at fraction [t]. Blocks that have to
 * fall first tremble in place, then drop with a bounce; the tapped block breaks into fragments.
 */
private fun DrawScope.drawTower(
    before: BalanceDrop, after: BalanceDrop, t: Float, cell: Float, removable: Set<Int>,
    preview: Set<Int>, wobble: Int, shards: List<Shard>, tips: Map<Int, Topple>, c: GamePalette, dark: Boolean,
) {
    val palette = bandColors(c)
    val ink = if (dark) 0.9f else 1f
    // Nothing moves for the first beat: that pause is what reads as "about to collapse".
    val drop = ((t - TREMBLE) / (1f - TREMBLE)).coerceIn(0f, 1f)
    val land = bounceOut(drop)

    // The base the hexagon has to reach.
    val baseTop = after.height * cell
    drawRoundRect(c.surfaceAlt, Offset(0f, baseTop), Size(size.width, size.height - baseTop), CornerRadius(cell * 0.18f))
    drawRoundRect(c.outline, Offset(0f, baseTop), Size(size.width, size.height - baseTop),
        CornerRadius(cell * 0.18f), style = Stroke(cell * 0.045f))

    val drops = after.dropsSince(before)
    val gone = before.blocks.map { it.id }.toSet() - after.blocks.map { it.id }.toSet()

    // The tapped block flashes, comes apart and is gone by the time the tower settles.
    before.blocks.filter { it.id in gone }.forEach { block ->
        val color = palette[block.color % palette.size]
        val fade = (1f - t / 0.42f).coerceAtLeast(0f)
        if (fade <= 0f) return@forEach
        val inset = cell * (0.05f + 0.4f * (1f - fade))
        block.cells.forEach { square ->
            drawRoundRect(color.copy(alpha = fade * ink),
                Offset(square.col * cell + inset, square.row * cell + inset),
                Size(cell - inset * 2f, cell - inset * 2f), CornerRadius(cell * 0.16f))
        }
        // A ring of light where the finger landed.
        val ring = cell * (0.6f + 1.4f * (1f - fade))
        val head = block.cells.minWith(compareBy({ it.row }, { it.col }))
        drawCircle(color.copy(alpha = fade * 0.45f), ring,
            Offset(head.col * cell + cell * 0.5f, head.row * cell + cell * 0.5f), style = Stroke(cell * 0.07f))
    }

    // Every remaining block: swung about its own corner if it toppled, otherwise lifted by the rows
    // it has yet to sink.
    after.blocks.forEach { block ->
        val color = palette[block.color % palette.size]
        val tip = tips[block.id]
        val turned = tip != null && tip.turn > 0
        val exposed = block.id in removable
        val fill = lerp(c.surface, color, if (exposed) 0.62f else 0.36f)
        val outline = color.copy(alpha = if (exposed) 1f else 0.5f)
        val swing = if (!turned) 1f else ((t - TREMBLE) / TURN).coerceIn(0f, 1f)
        if (turned && swing < 1f) {
            // Turn the squares that move about the corner they tip over, whole block and all.
            val hinge = if (tip.dir > 0) Offset((tip.pivot.col + 1) * cell, (tip.pivot.row + 1) * cell)
            else Offset(tip.pivot.col * cell, (tip.pivot.row + 1) * cell)
            rotate(tip.dir * tip.turn * smooth(swing), hinge) { squares(tip.origin, fill, outline, cell) }
            return@forEach
        }
        // Then the rest of the way down, once it has come to rest in its new shape. A piece that
        // merely broke off and dropped straight down has no turn to wait out.
        val settle = if (turned) ((t - TREMBLE - TURN) / (1f - TREMBLE - TURN)).coerceIn(0f, 1f) else drop
        val rows = if (tip == null) drops[block.id] ?: 0
        else (block.cells.minOf { it.row } - tip.swing.minOf { it.row }).coerceAtLeast(0)
        val sunk = rows * (1f - bounceOut(settle))
        val warned = block.id in preview || (rows > 0 && t < TREMBLE)
        val shake = when {
            block.id in preview -> sin((wobble + block.id) * 1.9f) * cell * 0.06f
            warned -> sin((t * 34f + block.id) * 1.4f) * cell * 0.05f * (1f - t / TREMBLE)
            else -> 0f
        }
        block.cells.forEach { square ->
            val at = Offset(square.col * cell + cell * 0.05f + shake, (square.row - sunk) * cell + cell * 0.05f)
            drawRoundRect(fill, at, Size(cell * 0.9f, cell * 0.9f), CornerRadius(cell * 0.16f))
            drawRoundRect(outline, at, Size(cell * 0.9f, cell * 0.9f),
                CornerRadius(cell * 0.16f), style = Stroke(cell * 0.055f))
            if (warned) drawRoundRect(c.highlight.copy(alpha = 0.85f), at, Size(cell * 0.9f, cell * 0.9f),
                CornerRadius(cell * 0.16f), style = Stroke(cell * 0.075f))
        }
    }

    // Fragments off the smashed block, arcing out and fading.
    val fly = (t / 0.72f).coerceAtMost(1f)
    if (fly < 1f) shards.forEach { s ->
        val alpha = (1f - fly) * ink
        val side = s.size * (1f - 0.5f * fly) * cell
        val at = Offset((s.x + s.vx * fly) * cell, (s.y + s.vy * fly + 3.1f * fly * fly) * cell)
        rotate(s.spin * fly * 420f, at) {
            drawRoundRect(s.color.copy(alpha = alpha), Offset(at.x - side / 2f, at.y - side / 2f),
                Size(side, side), CornerRadius(side * 0.3f))
        }
    }

    // The hexagon: big, rolling without slipping, and bouncing when the tower stops under it.
    val apothem = BalanceDrop.HEX_RADIUS.toFloat()
    val circum = apothem / 0.866f          // corner distance, and the side the hexagon rolls over
    val shift = after.hexX - before.hexX
    val x = ((before.hexX + shift * smooth(t)) * cell).toFloat()
    val y = ((before.hexY + (after.hexY - before.hexY) * land) * cell).toFloat()
    val risky = after.hexX < 1.4 + circum || after.hexX > after.width - 1.4 - circum
    val tint = when {
        after.status == DropStatus.LOST -> c.danger
        after.status == DropStatus.CLEARED -> c.success
        risky -> c.danger
        else -> c.highlight
    }
    // One flat face comes under it every side-length of travel, so that is how far it turns.
    val spin = Math.toRadians(60.0) * (shift * smooth(t)) / circum
    // Squat and spread on the beat it lands, then spring back to shape.
    val squash = if (after.hexY > before.hexY) 1f - 0.12f * sin(land * PI) else 1f
    val ry = cell * apothem * squash
    val rx = cell * circum / squash
    val cy = y + cell * apothem - ry
    drawOval(c.boardDark.copy(alpha = 0.2f * ink), Offset(x - rx * 0.8f, cy + ry - cell * 0.11f),
        Size(rx * 1.6f, cell * 0.22f))
    val body = hexagonPath(x, cy, rx, ry, spin)
    drawPath(body, lerp(c.surface, tint, 0.68f))
    drawPath(body, lerp(Color.White, tint, 0.2f), alpha = 0.95f, style = Stroke(rx * 0.22f, cap = StrokeCap.Round))
    drawPath(hexagonPath(x, cy, rx * 0.56f, ry * 0.56f, spin), lerp(Color.White, tint, 0.12f), alpha = 0.8f)
    if (risky && after.status == DropStatus.PLAYING) {
        drawPath(hexagonPath(x, cy, rx * 1.2f, ry * 1.2f, spin), c.danger.copy(alpha = 0.4f),
            style = Stroke(rx * 0.12f, cap = StrokeCap.Round))
    }
}

/** Corners of a flat-topped hexagon around (cx, cy), turned by [spin] radians. */
private fun hexagonPath(cx: Float, cy: Float, rx: Float, ry: Float, spin: Double): Path {
    val path = Path()
    for (i in 0 until 6) {
        val angle = Math.toRadians(60.0 * i) + spin
        val px = cx + rx * cos(angle).toFloat()
        val py = cy + ry * sin(angle).toFloat()
        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
    }
    path.close()
    return path
}

/** The squares of a block, inset a little so the tower reads as separate pieces. */
private fun DrawScope.squares(cells: List<Cell>, fill: Color, outline: Color, cell: Float) {
    cells.forEach { square ->
        val at = Offset(square.col * cell + cell * 0.05f, square.row * cell + cell * 0.05f)
        drawRoundRect(fill, at, Size(cell * 0.9f, cell * 0.9f), CornerRadius(cell * 0.16f))
        drawRoundRect(outline, at, Size(cell * 0.9f, cell * 0.9f), CornerRadius(cell * 0.16f),
            style = Stroke(cell * 0.055f))
    }
}

/** Eases out of the tremble and into the drop without a jerk at either end. */
private fun smooth(t: Float) = t * t * (3f - 2f * t)

/** Falls, overshoots a hair and settles: the thud of a block hitting what is left. */
private fun bounceOut(t: Float): Float {
    val u = t - 1f
    return 1f + 1.62f * u * u * u + 0.62f * u * u
}

/** How long the doomed blocks shake before anything actually moves, and how long a turn takes. */
private const val TREMBLE = 0.26f
private const val TURN = 0.45f

private const val PI = 3.1415926535897932f

/** The block under a tap, or null when the tap fell outside the tower. */
private fun tapBlock(game: BalanceDrop, x: Float, y: Float, cell: Float): Int? {
    val col = floor(x / cell).toInt()
    val row = floor(y / cell).toInt()
    if (row < 0 || col < 0 || row >= game.height || col >= game.width) return null
    return game.blockAt(row, col)
}
