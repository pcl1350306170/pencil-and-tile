package com.simplegamegen.sudoku.ui.tutorial

import com.simplegamegen.sudoku.ui.GameId

/** Tutorials for the number toys: no boards to solve, just numbers that grow. */
internal object KidsTutorials {
    /** The big count on top of the two halves you tap. */
    private fun touchScene(value: String, pressed: String = "", good: Boolean = false): Scene {
        val items = listOf(
            Item("display", 0f, 0f, 4f, 1.15f, Cell(text = value, fill = Fill.COVER),
                tone = if (good) Tone.GOOD else Tone.PLAIN, describe = "Shows $value"),
            Item("left", 0f, 1.3f, 1.9f, 1.6f, Cell(text = "−"), describe = "Left half takes away"),
            Item("right", 2.1f, 1.3f, 1.9f, 1.6f, Cell(text = "+"), describe = "Right half adds"),
        )
        val scene = Scene(4f, 2.95f, items, maxUnit = 64)
        return if (pressed.isEmpty()) scene else scene.tone(Tone.SELECTED, pressed)
    }

    /** A running or paused counter with its two buttons. */
    private fun tickScene(value: String, running: Boolean, pressed: String = ""): Scene {
        val items = listOf(
            Item("display", 0f, 0f, 4f, 1.3f, Cell(text = value, fill = Fill.COVER), describe = "Shows $value"),
            Item("toggle", 0f, 1.45f, 2.5f, 1.1f, Cell(text = if (running) "Pause" else "Start"),
                describe = if (running) "Pause button" else "Start button"),
            Item("reset", 2.7f, 1.45f, 1.3f, 1.1f, Cell(text = "Reset"), describe = "Reset button"),
        )
        val scene = Scene(4f, 2.6f, items, maxUnit = 64)
        return if (pressed.isEmpty()) scene else scene.tone(Tone.SELECTED, pressed)
    }

    /** Up to three terms of a sum, the buttons that place them and the running total. */
    private fun sumScene(terms: List<String>, total: String, pressed: String = "", good: Boolean = false): Scene {
        val items = mutableListOf<Item>()
        terms.forEachIndexed { i, value ->
            items += Item("c$i", i * 1.35f, 0.15f, 1.1f, 0.95f, Cell(text = value), describe = "Term $value")
            if (i > 0) items += Item("plus$i", i * 1.35f - 0.32f, 0.15f, 0.3f, 0.95f, Label("+", 0.4f), describe = "plus")
        }
        items += Item("add", 0f, 1.35f, 2.5f, 1f, Cell(text = "Add one"), describe = "Add one button")
        items += Item("back", 2.7f, 1.35f, 1.3f, 1f, Cell(text = "Back"), describe = "Take one back button")
        items += Item("total", 0f, 2.5f, 4f, 0.9f, Cell(text = "Total $total", fill = Fill.COVER),
            tone = if (good) Tone.GOOD else Tone.PLAIN, describe = "The total is $total")
        val scene = Scene(4f, 3.45f, items, maxUnit = 62)
        return if (pressed.isEmpty()) scene else scene.tone(Tone.SELECTED, pressed)
    }

    private val MonthHeads = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

    /** A month of [days] days whose 1st sits in grid column [lead], Monday first. */
    private fun monthScene(
        title: String, days: Int, lead: Int, picked: String = "", today: String = "",
        pressed: String = "", status: String = "",
    ): Scene {
        val items = mutableListOf<Item>()
        MonthHeads.forEachIndexed { i, name ->
            items += Item("h$i", i.toFloat(), 0f, 1f, 0.5f, Label(name, 0.3f), describe = name)
        }
        for (day in 1..days) {
            val slot = lead + day - 1
            items += Item("d$day", (slot % 7).toFloat(), 0.6f + (slot / 7) * 0.75f, 0.95f, 0.7f, Cell(text = day.toString()),
                tone = when {
                    day.toString() == picked -> Tone.SELECTED
                    day.toString() == today -> Tone.GOOD
                    else -> Tone.PLAIN
                },
                describe = "Day $day of $title")
        }
        items += Item("prev", 0f, 5.6f, 2.2f, 0.8f, Cell(text = "‹"), describe = "Previous month")
        items += Item("today", 2.4f, 5.6f, 2.2f, 0.8f, Cell(text = "Today"), describe = "Go back to today")
        items += Item("next", 4.8f, 5.6f, 2.2f, 0.8f, Cell(text = "›"), describe = "Next month")
        val scene = Scene(7f, 6.5f, items, maxUnit = 48, caption = status)
        return if (pressed.isEmpty()) scene else scene.tone(Tone.SELECTED, pressed)
    }

    val touch: Tutorial get() {
        val start = touchScene("0")
        val one = touchScene("1", pressed = "right")
        val edge = touchScene("99,999")
        val jumped = touchScene("100,000", pressed = "right", good = true)
        val backDown = touchScene("99,900", pressed = "left")
        val huge = touchScene("12,345,678", good = true)
        return Tutorial(
            GameId.NUMBER_TOUCH,
            "Tap the halves of the screen to count up to enormous numbers.",
            rules = listOf(
                "Tap the right half to add and the left half to take away; the count never goes below zero.",
                "Each tap adds 1 up to 99,999, then 100 up to 99,999,999, and 10,000 after that, so big numbers grow faster.",
                "Pick a clock of 1, 3 or 5 minutes, or play with no clock at all. When a clock runs out the taps simply stop.",
                "Start over clears the count back to zero and winds the clock back up.",
            ),
            tips = listOf(
                "Watch for the tap that makes the number gain a digit — that is when every tap gets bigger.",
                "Choose no clock when you only want to see how far the number can go.",
                "The taps counter shows how much work each new digit cost you.",
            ),
            steps = listOf(
                Step("Two halves and one huge number in the middle. The count starts at 0.", start),
                Step("Tap the right half to add to the number.", start, tap = setOf("right"), after = one,
                    then = "The screen shows 1, and every tap after this adds one more.", help = "The right half is the warmer, amber side."),
                Step("Keep tapping until you arrive at 99,999 — five nines. This is the interesting spot.", edge),
                Step("Tap the right half one more time from here.", edge, tap = setOf("right"), after = jumped,
                    then = "Six figures, and from now on each tap adds 100 instead of 1.", help = "It's the same half — it just moves further."),
                Step("The left half takes that same size away.", jumped, tap = setOf("left"), after = backDown,
                    then = "99,900: back down by one stride of 100."),
                Step("On to eight figures in a few dozen taps. Set a clock and see how high you can get before it runs out.", huge),
            ),
        )
    }

    val tick: Tutorial get() {
        val still = tickScene("0", running = false)
        val going = tickScene("0", running = true, pressed = "toggle")
        val ten = tickScene("10", running = true)
        val held = tickScene("14", running = false, pressed = "toggle")
        val reset = tickScene("0", running = false, pressed = "reset")
        return Tutorial(
            GameId.NUMBER_TICK,
            "A number that climbs by itself, so you can watch big numbers arrive.",
            rules = listOf(
                "The count goes up by one again and again on its own, at the pace you choose.",
                "Start sets it going and Pause holds it where it is; nothing is lost while it waits.",
                "You pick the starting number and one of four paces, from every 2 seconds to five times a second.",
                "Reset stops the count and returns it to where it began.",
            ),
            tips = listOf(
                "Pause it just before a round number and guess what comes next.",
                "Start at 1,000,000 to watch seven-figure numbers tick upward.",
                "Rainbow colours make the beat easy to see; turn them off for a calmer screen.",
            ),
            steps = listOf(
                Step("This toy only counts, and it counts by itself. Right now the number sits still at 0.", still),
                Step("Tap Start to set it going.", still, tap = setOf("toggle"), after = going,
                    then = "The number climbs by one on every beat.", help = "Start is the wide button under the number."),
                Step("At every 2 seconds this reaches 10 in twenty seconds. Faster paces race ahead.", ten),
                Step("Tap Pause to hold the number where it is.", ten, tap = setOf("toggle"), after = held,
                    then = "Held at 14, exactly where you stopped it — nothing is lost."),
                Step("Tap Reset to send it back to the start.", held, tap = setOf("reset"), after = reset,
                    then = "Back to 0 and waiting for Start again."),
                Step("Pick a pace and a starting number below the big display, then sit back and watch it climb.", reset),
            ),
        )
    }

    val addThemUp: Tutorial get() {
        val oneTerm = sumScene(listOf("1"), "1")
        val twoTerms = sumScene(listOf("1", "2"), "3", pressed = "add")
        val threeTerms = sumScene(listOf("1", "2", "3"), "6", pressed = "add", good = true)
        val onesRow = sumScene(listOf("1", "1", "1"), "3")
        return Tutorial(
            GameId.ADD_THEM_UP,
            "Build a sum one term at a time and watch the total grow.",
            rules = listOf(
                "Tap Add one to place the next term of the sum; Back takes the last one off again.",
                "In the counting way every term is 1, so five terms make 5.",
                "In the adding way the terms run 1, 2, 3 and on, so the total climbs faster each time.",
                "A board holds 5, 10, 20 or 50 terms by level; the total updates with every term you place.",
            ),
            tips = listOf(
                "Guess the next total before you tap, then check.",
                "Five lots of one is five — that is what multiplying means.",
                "Filling a whole board shows the staircase totals 1, 3, 6, 10, 15 and on.",
            ),
            steps = listOf(
                Step("A sum starts with a single term: one 1. Nothing has been added yet beyond it.", oneTerm),
                Step("Tap Add one to place the next term.", oneTerm, tap = setOf("add"), after = twoTerms,
                    then = "1 + 2 makes the total 3.", help = "Add one is the wide button below the terms."),
                Step("Tap Add one again, and the terms keep stepping up.", twoTerms, tap = setOf("add"), after = threeTerms,
                    then = "1 + 2 + 3 is 6. Each new term is bigger than the last, so the total races away."),
                Step("Switch to the counting way and the terms are all ones.", onesRow,
                    then = "Three lots of one make 3 — which is exactly what 3 × 1 means."),
                Step("Fill the whole board to see the staircase of totals; Back undoes one term at a time.", threeTerms),
            ),
        )
    }

    val calendar: Tutorial get() {
        val december = monthScene("December 2026", days = 31, lead = 1, today = "28", status = "Today is 28 December 2026")
        val picked = monthScene("December 2026", days = 31, lead = 1, today = "28", picked = "15",
            pressed = "d15", status = "15 December 2026 · 13 days ago")
        val january = monthScene("January 2027", days = 31, lead = 4, today = "", pressed = "next",
            status = "January 2027 has 31 days and starts on a Friday")
        val home = monthScene("December 2026", days = 31, lead = 1, today = "28", pressed = "today",
            status = "Today is 28 December 2026")
        val ancient = monthScene("March 44 BC", days = 31, lead = 4, today = "",
            status = "15 March 44 BC · 2,069 years before today")
        return Tutorial(
            GameId.CALENDAR,
            "Look up any month from 3000 BC to the year 3026 and see how far a day sits from today.",
            rules = listOf(
                "Weeks start on Monday, and the shaded squares belong to the month before or after.",
                "Tap any day to read its full name, its place in the year and how many days it is from today.",
                "Jump by 1, 10, 100 or 1,000 years, step month by month, or type a year such as 2026, -44 or 44 BC.",
                "Years divisible by 4 are leap years with 29 February, except every 100th year unless it divides by 400.",
            ),
            tips = listOf(
                "Use Today to snap back from wherever you have wandered.",
                "The century strip at the bottom carries you across the whole 6,026-year range.",
                "Leap years are the reason a birthday drifts a weekday now and then.",
            ),
            steps = listOf(
                Step("This is one month: 2026 December, with Monday in the first column. The green day is today.", december),
                Step("Tap a day to pick it out and read what the calendar knows about it.", december,
                    tap = setOf("d15"), after = picked, then = "15 December 2026 was 13 days before today."),
                Step("Tap › to walk into next month.", picked, tap = setOf("next"), after = january,
                    then = "January 2027 begins on a Friday, so the first four squares of its grid belong to December.",
                    help = "The › button sits at the bottom right of the month."),
                Step("Tap Today to come back home.", january, tap = setOf("today"), after = home,
                    then = "Straight back to this month and today's date."),
                Step("Type a year such as -44 and the calendar shows Rome's calendar — proleptic Gregorian all the way to 3000 BC.", ancient,
                    then = "Weekdays stay exact across the era boundary, because year 0 is 1 BC here."),
            ),
        )
    }

    /** A sum with its printed choices. [tapped] is what was hit, [right] the answer that was right. */
    private fun cardScene(sum: String, choices: List<String>, tapped: String = "", right: String = "", clock: String = "8 s"): Scene {
        val items = mutableListOf(
            Item("sum", 0f, 0f, 4f, 1.05f, Cell(text = sum, fill = Fill.COVER), describe = "The sum $sum"),
            Item("clock", 0f, 1.2f, 4f, 0.38f, Cell(text = clock, fill = Fill.LIGHT), describe = "Time left on this card"),
        )
        choices.forEachIndexed { i, value ->
            items += Item("c$i", (i % 2) * 2.1f, 1.75f + (i / 2) * 1.05f, 1.9f, 0.9f, Cell(text = value),
                tone = when (value) { right -> Tone.GOOD; tapped -> Tone.WRONG; else -> Tone.PLAIN },
                describe = "Answer choice $value")
        }
        return Scene(4f, if (choices.size > 2) 3.8f else 2.75f, items, maxUnit = 60)
    }

    /** Ten quick sums, tapped from the choices printed under the card. */
    val arithmeticPark: Tutorial get() {
        val open = cardScene("7 × 8", listOf("54", "56", "58"), clock = "10 s")
        val hit = cardScene("7 × 8", listOf("54", "56", "58"), tapped = "56", right = "56", clock = "7 s")
        val missed = cardScene("9 × 6", listOf("54", "56", "64"), tapped = "56", right = "54")
        val next = cardScene("63 ÷ 9", listOf("6", "7", "8"), clock = "10 s")
        val slow = cardScene("48 ÷ 6", listOf("6", "7", "8", "9"), clock = "no clock")
        return Tutorial(
            GameId.ARITHMETIC_PARK,
            "Ten quick sums, one card at a time, tapped from the choices on the card.",
            rules = listOf(
                "A right answer pays 10 points and lengthens your run; the run is how many you got in a row.",
                "A wrong answer pays nothing and starts the run over, but the card stays up so you can see which one was right.",
                "Gentle prints three choices and gives 14 seconds a card, Steady four and 10 seconds, Sharp five and 7.",
                "Switch the count-down off to keep all ten cards with no clock at all.",
            ),
            tips = listOf(
                "The drill is dealt from a seed, so a round you leave can be come back to.",
                "Division cards are built backwards from the table, so they always divide exactly.",
                "Beat your own best run rather than the score: the run is the part that gets hard.",
            ),
            steps = listOf(
                Step("The card shows a sum and the answers it will accept. This one asks 7 × 8.", open),
                Step("Tap the answer you think is right.", open, tap = setOf("c1"), after = hit,
                    then = "56 is right: it glows green, 10 points land and the run becomes 1.",
                    help = "Every choice on the card can be tapped; only one is right."),
                Step("A wrong tap is just as calm. The one you hit turns red and the right answer shows beside it.", missed),
                Step("After a short beat the card turns over and the next one is dealt.", next),
                Step("On Gentle the clock is long; switch it off and the card waits for you.", slow,
                    then = "No timer, four choices to read, and no rush at all."),
            ),
        )
    }
}
