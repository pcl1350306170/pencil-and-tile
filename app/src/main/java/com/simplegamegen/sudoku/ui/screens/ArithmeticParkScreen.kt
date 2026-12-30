package com.simplegamegen.sudoku.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.simplegamegen.sudoku.SudokuApp
import com.simplegamegen.sudoku.calc.ArithmeticPark
import com.simplegamegen.sudoku.calc.ParkStatus
import com.simplegamegen.sudoku.data.Outcome
import com.simplegamegen.sudoku.data.PuzzleFactory
import com.simplegamegen.sudoku.data.Result
import com.simplegamegen.sudoku.ui.GameId
import com.simplegamegen.sudoku.ui.PlayViewModel
import com.simplegamegen.sudoku.ui.components.InfoChip
import com.simplegamegen.sudoku.ui.components.OptionGroup
import com.simplegamegen.sudoku.ui.i18n.Text
import com.simplegamegen.sudoku.ui.i18n.say
import com.simplegamegen.sudoku.ui.playerRecords
import com.simplegamegen.sudoku.ui.theme.LocalGameLook
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map

/** How a finished round is read back, worst first to match [ArithmeticPark.verdict]. */
private val ParkVerdicts = listOf(
    "Keep going — these get easier with practice.",
    "Good try. A little more practice and they stick.",
    "Nice work, nearly all of them.",
    "Perfect! You know this drill cold.",
)

val ArithmeticParkSetup: (PuzzleFactory) -> PlaySetup<ArithmeticPark> = { factory ->
    PlaySetup(
        rules = "Ten quick sums. Tap the answer: a right one pays 10 points and lengthens your run, a wrong one " +
            "stays on the card beside the correct answer and starts the run over. Gentle prints three choices and " +
            "gives fourteen seconds a card, Steady four and ten seconds, Sharp five and seven. Turn the count-down " +
            "off to take your time. The sums come from a seed, so a round you leave is still there when you come back.",
        settingTitle = "Drill", settings = ArithmeticPark.MODES,
        describe = { ArithmeticPark.MODES[it] },
        settingOf = { it.mode },
        inProgress = { it.status == ParkStatus.PLAYING },
        subtitle = { "${it.score} points · ${it.right} of ${ArithmeticPark.QUESTIONS} right" },
        create = { mode -> { factory.custom(
            "park:$mode",
            { seed -> ArithmeticPark.generate(seed, mode, 1, true) },
            verify = { it.status == ParkStatus.PLAYING },
            fingerprint = { p -> (0 until ArithmeticPark.QUESTIONS).joinToString(";") { i -> ArithmeticPark.deal(p.seed, p.mode, p.pace, i).text } },
        ) } },
        identity = { it.seed.toString() },
        outcome = { g -> if (g.status == ParkStatus.DONE) Outcome(Result.WON, g.score.toLong()) else null },
    )
}

/** Arithmetic park: ten quick sums, tapped answer-first, with a clock you can switch off. */
@Composable
fun ArithmeticParkScreen(nav: NavController, vm: PlayViewModel<ArithmeticPark>, factory: PuzzleFactory) {
    val setup = remember(factory) { ArithmeticParkSetup(factory) }
    PlayShell(nav, vm, GameId.ARITHMETIC_PARK, setup, scroll = false) { game, _ ->
        val c = LocalGameLook.current.colors
        val app = LocalContext.current.applicationContext as SudokuApp
        val sounds = app.sounds
        val soundOn by app.appearance.settings.map { it.soundOn }.collectAsStateWithLifecycle(true)
        val card = game.card
        val best = playerRecords()?.bestScores(GameId.ARITHMETIC_PARK.name, false)?.get(ArithmeticPark.MODES[game.mode])
        // The card stays face up for a beat so what was tapped sits beside what was right.
        val settled by rememberUpdatedState(game.picked != null)
        var left by remember { mutableStateOf(game.seconds) }

        LaunchedEffect(game.asked, game.timed, game.pace, game.status) {
            if (!game.timed || game.status != ParkStatus.PLAYING) return@LaunchedEffect
            left = game.seconds
            while (left > 0 && !settled) {
                delay(1000)
                left--
            }
            if (left <= 0 && !settled && game.status == ParkStatus.PLAYING) {
                if (soundOn) sounds.wrong()
                vm.play(null) { it.timeout() }
            }
        }
        LaunchedEffect(game.picked) {
            if (game.picked == null) return@LaunchedEffect
            delay(950)
            vm.play(null) { it.turn() }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            InfoChip("Card ${minOf(game.asked + 1, ArithmeticPark.QUESTIONS)} of ${ArithmeticPark.QUESTIONS}")
            InfoChip("${game.score} points", emphasized = game.score > 0)
            InfoChip("Run ${game.streak}")
            if (best != null) InfoChip("Best ${best.toInt()}")
        }
        if (game.status == ParkStatus.DONE) {
            WinBanner("${ParkVerdicts[game.verdict]} · ${game.right} of ${ArithmeticPark.QUESTIONS} right · best run ${game.bestStreak}")
        }

        Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(card.text, fontSize = 44.sp, fontWeight = FontWeight.Bold, color = c.text, maxLines = 1,
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = say("What is ${card.text}") })
            if (game.timed && game.status == ParkStatus.PLAYING) {
                val share = (left.toFloat() / game.seconds).coerceIn(0f, 1f)
                Box(Modifier.fillMaxWidth().height(10.dp).background(c.surfaceAlt, MaterialTheme.shapes.small)) {
                    Box(Modifier.fillMaxWidth(share).height(10.dp)
                        .background(if (share > 0.34f) c.success else c.danger, MaterialTheme.shapes.small))
                }
                Text("$left s left", style = MaterialTheme.typography.bodySmall, color = c.muted)
            }
            card.options.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    row.forEach { option ->
                        val shown = when {
                            game.picked == null -> null
                            option == card.answer -> c.success
                            option == game.picked -> c.danger
                            else -> null
                        }
                        Button(
                            onClick = {
                                if (game.picked != null) return@Button
                                if (soundOn) { if (option == card.answer) sounds.right() else sounds.wrong() }
                                vm.play(null) { it.pick(option) }
                            },
                            colors = shown?.let { ButtonDefaults.buttonColors(containerColor = it, contentColor = c.surface) }
                                ?: ButtonDefaults.buttonColors(),
                            enabled = game.status == ParkStatus.PLAYING,
                            modifier = Modifier.weight(1f).height(64.dp),
                        ) { Text(option.toString(), fontSize = 26.sp, fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
            OptionGroup("Pace", (0 until ArithmeticPark.PACES.size).toList(), game.pace, { ArithmeticPark.PACES[it] }) { picked ->
                vm.play(null) { it.copy(pace = picked) }
            }
            Text("${ArithmeticPark.CHOICES[game.pace]} choices · ${game.seconds} s a card",
                style = MaterialTheme.typography.bodySmall, color = c.muted)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Count down", style = MaterialTheme.typography.bodyMedium, color = c.text)
                Switch(checked = game.timed, onCheckedChange = { on -> vm.play(null) { it.copy(timed = on) } })
                Text(if (game.timed) "Each card is timed." else "No clock, no pressure.",
                    style = MaterialTheme.typography.bodySmall, color = c.muted)
            }
            OutlinedButton(onClick = { vm.play(null) { ArithmeticPark.generate(it.seed, it.mode, it.pace, it.timed) } },
                modifier = Modifier.fillMaxWidth()) { Text("Start the ten cards again") }
        }
    }
}
