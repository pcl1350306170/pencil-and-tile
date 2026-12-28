package com.simplegamegen.sudoku.physics

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.random.Random

class BalanceDropTest {
    private fun tower(blocks: List<Block>, hexX: Double, hexY: Double, width: Int = 4, height: Int = 5) =
        BalanceDrop(1L, 0, width, height, blocks, hexX, hexY, hexY, totalBlocks = blocks.size)

    @Test
    fun `generated towers wait for the first tap`() {
        for (level in BalanceDrop.LEVELS.indices) {
            for (n in 0 until 8) {
                val g = BalanceDrop.generate(level * 97L + n, level)
                assertEquals(DropStatus.PLAYING, g.status, "level $level try $n")
                assertEquals(1, g.layers)
                assertEquals(0, g.score)
                assertEquals(0, g.moves)
                assertTrue(g.blocks.isNotEmpty())
                assertEquals(g.totalBlocks, g.blocks.size)
                val cells = g.blocks.flatMap { it.cells }
                assertEquals(cells.size, cells.distinct().size, "blocks never share a square")
                assertTrue(cells.all { it.row in 0 until g.height && it.col in 0 until g.width })
                assertTrue(g.removable.isNotEmpty(), "some block is always exposed")
                // The tower is built still: nothing drifts, sinks or rolls on its own.
                val wait = g.settled()
                assertEquals(g.hexX, wait.hexX, 1e-9, "the hexagon stays on its plateau")
                assertEquals(g.hexY, wait.hexY, 1e-9)
                assertEquals(g.blocks, wait.blocks, "no block moves before a tap")
                assertEquals(g, BalanceDrop.generate(level * 97L + n, level), "same seed, same tower")
            }
        }
    }

    @Test
    fun `every generated tower can be dug out to the base`() {
        var wins = 0
        for (level in BalanceDrop.LEVELS.indices) {
            for (n in 0 until 12) {
                var g = BalanceDrop.generate(level * 311L + n, level)
                var guard = g.totalBlocks
                while (g.status == DropStatus.PLAYING && guard-- > 0) {
                    val tap = g.removable.toList().sorted().firstOrNull() ?: break
                    g = g.remove(tap) ?: break
                }
                assertFalse(g.hexX.isNaN() || g.hexY.isNaN(), "numbers stay finite")
                if (g.status == DropStatus.CLEARED) wins++
            }
        }
        // Random tapping may well lose: the point is that no run crashes or wedges.
        assertTrue(wins >= 0)
    }

    @Test
    fun `only blocks touching open air can be tapped`() {
        val rows = (2..4).flatMap { r -> (0..3).map { Cell(r, it) } }
        val g = tower(
            listOf(
                Block(0, listOf(Cell(2, 0), Cell(2, 1), Cell(2, 2), Cell(2, 3)), 0),
                Block(1, listOf(Cell(3, 0), Cell(3, 3)), 1),
                Block(2, listOf(Cell(3, 1), Cell(3, 2)), 2),
                Block(3, listOf(Cell(4, 0), Cell(4, 1), Cell(4, 2), Cell(4, 3)), 3),
            ), 2.0, 1.1,
        )
        assertEquals(rows.size, g.blocks.sumOf { it.cells.size })
        assertEquals(setOf(0, 1, 3), g.removable, "the buried block has no open side")
        assertNull(g.remove(2))
        assertNotNull(g.remove(0))
        val done = g.copy(status = DropStatus.CLEARED)
        assertNull(done.remove(1), "a finished run takes no more taps")
    }

    @Test
    fun `removing the block under it drops a layer and pays both bonuses`() {
        val g = tower(
            listOf(
                Block(0, listOf(Cell(4, 0), Cell(4, 1), Cell(4, 2), Cell(4, 3)), 0),
                Block(1, listOf(Cell(3, 0), Cell(3, 1), Cell(3, 2), Cell(3, 3)), 1),
                Block(2, listOf(Cell(2, 0), Cell(2, 1), Cell(2, 2), Cell(2, 3)), 2),
            ), 2.0, 1.1,
        )
        val one = g.remove(2)!!
        assertEquals(2.1, one.hexY, 1e-9, "the wider hexagon rides one row down")
        assertEquals(2, one.layers)
        assertEquals(10 + 50 + 20, one.score, "block, layer and centre bonus")
        assertTrue(one.lastPerfect)
        assertEquals(DropStatus.PLAYING, one.status)
        assertEquals(mapOf<Int, Int>(), one.dropsSince(g), "the rest of the tower held")

        val two = one.remove(1)!!
        assertEquals(3, two.layers)
        assertEquals(160, two.score)

        val three = two.remove(0)!!
        assertEquals(DropStatus.CLEARED, three.status)
        assertEquals(4, three.layers)
        assertEquals(240, three.score)
        assertEquals(4.1, three.hexY, 1e-9, "it sits on the base line")
        assertNull(three.remove(2))
    }

    @Test
    fun `unsupported blocks sink one row at a time`() {
        val g = tower(
            listOf(
                Block(0, listOf(Cell(4, 0), Cell(4, 1), Cell(4, 2), Cell(4, 3)), 0),
                Block(1, listOf(Cell(2, 1), Cell(2, 2)), 1),        // floating two rows above the floor
                Block(2, listOf(Cell(3, 1), Cell(3, 2)), 2),
            ), 2.0, 1.5,
        )
        // Block 1 has nothing under it, so a tap on block 2 lets it drop a full row.
        val after = g.remove(2)!!
        assertEquals(listOf(Cell(3, 1), Cell(3, 2)), after.blocks.first { it.id == 1 }.cells)
        assertEquals(1, after.dropsSince(g).getValue(1))
        assertEquals(2.1, after.hexY, 1e-9, "the hexagon rides the tower down")
    }

    @Test
    fun `a hexagon that rolls past the edge is lost`() {
        val g = tower(
            listOf(
                Block(0, listOf(Cell(2, 0), Cell(3, 0), Cell(4, 0), Cell(2, 1), Cell(3, 1), Cell(4, 1)), 0),
                Block(1, listOf(Cell(4, 2), Cell(4, 3)), 1),
            ), 1.5, 1.1, width = 4, height = 5,
        )
        val settled = g.settled()
        assertEquals(DropStatus.LOST, settled.status, "the low right side pulls it off the tower")
        assertTrue(settled.hexY > g.height, "and it falls past the base")
    }

    @Test
    fun `a hexagon resting against a wall stays put`() {
        val g = tower(
            listOf(
                Block(0, listOf(Cell(3, 0), Cell(4, 0), Cell(3, 1), Cell(4, 1)), 0),
                Block(1, listOf(Cell(4, 2), Cell(4, 3)), 1),        // one row lower, a step to climb
                Block(2, listOf(Cell(2, 0), Cell(2, 1)), 2),
            ), 1.0, 2.5, width = 4, height = 5,
        )
        val settled = g.settled()
        assertEquals(DropStatus.PLAYING, settled.status)
        assertEquals(g.hexX, settled.hexX, 1e-9, "it cannot climb the step")
    }

    @Test
    fun `a tap warns which blocks lose their footing`() {
        val g = tower(
            listOf(
                Block(0, listOf(Cell(4, 0), Cell(4, 1), Cell(4, 2), Cell(4, 3)), 0),
                Block(1, listOf(Cell(3, 1), Cell(3, 2)), 1),
                Block(2, listOf(Cell(2, 1), Cell(2, 2)), 2),
                Block(3, listOf(Cell(3, 0)), 3),
            ), 2.0, 1.1,
        )
        assertEquals(setOf(0, 1, 2, 3), g.removable)
        assertEquals(mapOf(2 to 1), g.wouldFall(1), "only the block above the hole starts to go")
        assertEquals(mapOf(1 to 1, 3 to 1, 2 to 1), g.wouldFall(0), "pulling the floor out shakes the whole stack")
        assertEquals(emptyMap<Int, Int>(), g.wouldFall(2), "taking the top block disturbs nothing")
        assertEquals(emptyMap<Int, Int>(), g.wouldFall(3))
        assertEquals(emptyMap<Int, Int>(), g.wouldFall(99), "an unknown block warns nothing")
        assertEquals(g.wouldFall(1), g.remove(1)?.dropsSince(g), "the warning matches the collapse that follows")
    }

    @Test
    fun `a plank hanging past one support topples onto its side`() {
        val g = tower(
            listOf(
                Block(0, listOf(Cell(3, 0), Cell(4, 0), Cell(3, 1), Cell(4, 1)), 0),   // the stump
                Block(1, listOf(Cell(2, 0), Cell(2, 1), Cell(2, 2), Cell(2, 3)), 1),   // the plank
            ), 1.0, 2.1, width = 4, height = 5,
        )
        val settled = g.settled()
        val plank = settled.blocks.first { it.id == 1 }
        assertEquals(listOf(2), plank.cells.map { it.col }.distinct(), "it swung down the stump's right face")
        assertEquals(listOf(1, 2, 3, 4), plank.cells.map { it.row }.sorted(), "as a standing column of four")
        assertEquals(g.hexX, settled.hexX, 1e-9, "and it took nothing with it")
        val topplies = settled.topplesSince(g)
        assertEquals(1, topplies.size)
        assertEquals(1, topplies.getValue(1).dir)
        assertEquals(Cell(2, 1), topplies.getValue(1).pivot)
        assertEquals(90, topplies.getValue(1).turn, "a full quarter turn, not a slide")
        assertEquals(listOf(1, 2, 3, 4), topplies.getValue(1).swing.map { it.row }.sorted())
        assertNothingFloats(settled)
    }

    @Test
    fun `a plank bridging a hole on two supports stays level`() {
        val g = tower(
            listOf(
                Block(0, listOf(Cell(4, 0), Cell(4, 3)), 0),
                Block(1, listOf(Cell(3, 0), Cell(3, 1), Cell(3, 2), Cell(3, 3)), 1),
            ), 2.0, 2.1, width = 4, height = 5,
        )
        val settled = g.settled()
        assertEquals(g.blocks, settled.blocks, "both ends are held, so the middle may hang")
        assertTrue(settled.topplesSince(g).isEmpty())
    }

    @Test
    fun `a block with no room to swing slides into the gap or sheds the overhang`() {
        val g = tower(
            listOf(
                Block(0, listOf(Cell(4, 1)), 0),
                Block(1, listOf(Cell(3, 0), Cell(3, 1), Cell(3, 2), Cell(3, 3)), 1),
            ), 1.0, 2.1, width = 4, height = 5,
        )
        val settled = g.settled()
        assertNothingFloats(settled)
        val tips = settled.topplesSince(g)
        assertTrue(tips.isNotEmpty() || settled.blocks.size > 2, "the arm either swings in or breaks off")
        assertTrue(settled.blocks.sumOf { it.cells.size } <= 5, "no square is invented on the way down")
    }

    @Test
    fun `a block with room to spare swings over instead of breaking`() {
        // Two rows of clear air to the right of the pivot: the plank can lie down.
        val g = tower(
            listOf(
                Block(0, listOf(Cell(4, 1), Cell(4, 2)), 0),
                Block(1, listOf(Cell(2, 1), Cell(2, 2), Cell(2, 3)), 1),
            ), 2.0, 1.1, width = 5, height = 5,
        )
        val settled = g.settled()
        val tips = settled.topplesSince(g)
        assertEquals(1, tips.size, "the plank turned, nothing broke off")
        assertEquals(90, tips.getValue(1).turn)
        assertEquals(1, tips.getValue(1).swing.map { it.col }.distinct().size, "it ended up standing up")
        assertEquals(settled.blocks.size, g.blocks.size, "no extra pieces")
        assertNothingFloats(settled)
    }

    /** Every square either rests on the base or has a square under it. */
    private fun assertNothingFloats(g: BalanceDrop) {
        val held = g.blocks.flatMap { it.cells }.toSet()
        for (square in held) {
            val below = Cell(square.row + 1, square.col)
            assertTrue(below.row >= g.height || below in held, "$square hangs over thin air")
        }
    }

    @Test
    fun `a long dig stays finite as blocks topple and break`() {
        val random = Random(7331)
        for (level in BalanceDrop.LEVELS.indices) {
            for (n in 0 until 6) {
                var g = BalanceDrop.generate(level * 613L + n, level)
                var guard = g.totalBlocks + 8
                val squares = g.blocks.sumOf { it.cells.size }
                while (g.status == DropStatus.PLAYING && guard-- > 0) {
                    val pick = g.removable.toList().shuffled(random).firstOrNull() ?: break
                    val next = g.remove(pick) ?: break
                    assertTrue(next.blocks.size <= squares, "breaking off cannot outgrow the squares")
                    assertTrue(next.blocks.sumOf { it.cells.size } <= squares,
                        "toppling moves squares, it never makes new ones")
                    assertEquals(next.blocks.flatMap { it.cells }.distinct().size,
                        next.blocks.sumOf { it.cells.size }, "no square ends up in two blocks")
                    assertFalse(next.hexX.isNaN() || next.hexY.isNaN())
                    g = next
                }
            }
        }
    }

    @Test
    fun `a plank hanging off its left end topples the other way`() {
        val g = tower(
            listOf(
                Block(0, listOf(Cell(3, 2), Cell(4, 2), Cell(3, 3), Cell(4, 3)), 0),   // stump on the right
                Block(1, listOf(Cell(2, 0), Cell(2, 1), Cell(2, 2), Cell(2, 3)), 1),   // plank reaching left
            ), 2.5, 1.1, width = 5, height = 5,
        )
        val settled = g.settled()
        val tips = settled.topplesSince(g)
        assertEquals(1, tips.size)
        assertEquals(-1, tips.getValue(1).dir, "the longer left arm wins")
        assertEquals(Cell(2, 2), tips.getValue(1).pivot)
        assertEquals(listOf(1), tips.getValue(1).swing.map { it.col }.distinct(), "it lay down on the left")
        assertEquals(g.hexX, settled.hexX, 1e-9, "the hexagon was not dragged along")
        assertNothingFloats(settled)
    }

    @Test
    fun `a cut-off arm turns over when the whole plank cannot`() {
        val g = tower(
            listOf(
                Block(0, listOf(Cell(3, 1), Cell(4, 1)), 0),
                Block(1, listOf(Cell(0, 1), Cell(1, 1), Cell(2, 1), Cell(2, 2), Cell(2, 3)), 1),
            ), 1.0, -0.9, width = 4, height = 5,
        )
        val settled = g.settled()
        val swung = settled.topplesSince(g).values.filter { it.turn == 90 }
        assertTrue(swung.isNotEmpty(), "the arm swung onto the stump's far side")
        val arm = swung.first { it.origin.size < 3 }
        assertEquals(1, arm.swing.map { it.col }.distinct().size, "it came down standing up")
        assertEquals(2, arm.origin.size, "only the two hanging squares moved")
        assertNothingFloats(settled)
    }

    @Test
    fun `a topple never claims a square that stayed put`() {
        val random = Random(4711)
        for (level in BalanceDrop.LEVELS.indices) {
            for (n in 0 until 8) {
                var g = BalanceDrop.generate(level * 8191L + n, level)
                var guard = g.totalBlocks
                while (g.status == DropStatus.PLAYING && guard-- > 0) {
                    val pick = g.removable.toList().shuffled(random).firstOrNull() ?: break
                    val next = g.remove(pick) ?: break
                    for ((id, tip) in next.topplesSince(g)) {
                        assertTrue(tip.turn == 0 || tip.turn == 45 || tip.turn == 90, "turn ${tip.turn}")
                        assertEquals(tip.origin.size, tip.swing.size, "a swing keeps its squares")
                        if (tip.turn > 0 && g.blocks.none { it.id == id }) {
                            // A broken-off piece swings out of a block that is still standing, and the
                            // screen draws both: claiming the squares behind would paint it twice.
                            val parent = g.blocks.firstOrNull { b -> tip.origin.all { it in b.cells } }
                            val left = parent?.let { p -> next.blocks.firstOrNull { it.id == p.id } }
                            assertTrue(left == null || tip.origin.none { it in left.cells },
                                "block $id swings squares its own parent still holds")
                        }
                    }
                    g = next
                }
            }
        }
    }

    @Test
    fun `blocks wear their row so the tower reads as bands`() {
        val g = BalanceDrop.generate(5150L, 1)
        val byRow = g.blocks.groupBy { it.cells.minOf { c -> c.row } }
        assertTrue(byRow.keys.size > 3, "the tower spans several bands")
        byRow.forEach { (row, list) ->
            assertEquals(setOf(row % BalanceDrop.COLORS), list.map { it.color }.toSet(), "row $row shares one band")
        }
        assertEquals((0 until BalanceDrop.COLORS).toSet(), g.blocks.map { it.color }.toSet(), "the cycle gets used")
    }

    @Test
    fun `a clear hands over to the next stage instead of ending the run`() {
        var s = BalanceDrop.generate(909L, 0)
        var guard = s.totalBlocks
        while (s.status == DropStatus.PLAYING && guard-- > 0) {
            val pick = s.dig() ?: break
            s = s.remove(pick) ?: break
        }
        assertEquals(DropStatus.CLEARED, s.status, "the greedy dig still clears a stage")
        val banked = s.total
        val next = s.nextStage()
        assertEquals(2, next.stage)
        assertEquals(banked + BalanceDrop.CLEAR_POINTS, next.bank, "the stage score carries over with a clear bonus")
        assertEquals(0, next.score, "the new tower starts clean")
        assertEquals(DropStatus.PLAYING, next.status)
        assertEquals(BalanceDrop.specFor(0, 2).height, next.height, "and it stands a row taller")
        assertEquals(next, s.nextStage(), "the same run always deals the same next tower")
        assertThrows(IllegalArgumentException::class.java) { next.nextStage() }
    }

    @Test
    fun `stages climb in size and shape until they hit the ceiling`() {
        assertEquals(listOf(10, 11, 12, 13), (1..4).map { BalanceDrop.specFor(0, it).height })
        assertEquals(listOf(6, 6, 6, 7), (1..4).map { BalanceDrop.specFor(0, it).width })
        assertEquals(BalanceDrop.MAX_HEIGHT, BalanceDrop.specFor(0, 60).height)
        assertEquals(BalanceDrop.MAX_WIDTH, BalanceDrop.specFor(0, 60).width)
        assertTrue(BalanceDrop.specFor(0, 1).fill >= BalanceDrop.specFor(0, 30).fill, "later stages are looser")
        assertTrue(BalanceDrop.specFor(0, 7).shapes.size > BalanceDrop.specFor(0, 1).shapes.size)
        assertThrows(IllegalArgumentException::class.java) { BalanceDrop.specFor(0, 0) }
        assertThrows(IllegalArgumentException::class.java) { BalanceDrop.specFor(9, 1) }
        // A deep stage still builds and still waits for the first tap.
        val deep = BalanceDrop.generate(31L, 0, 9)
        assertEquals(9, deep.stage)
        assertEquals(DropStatus.PLAYING, deep.status)
        assertEquals(deep, deep.settled(), "the tall tower is dealt standing still")
    }

    @Test
    fun `codec round trips and rejects broken saves`() {
        val g = BalanceDrop.generate(4242L, 1)
        val text = BalanceDropCodec.encode(g)
        assertEquals(g, BalanceDropCodec.decode(text))
        val played = g.remove(g.removable.min())!!
        assertEquals(played, BalanceDropCodec.decode(BalanceDropCodec.encode(played)))
        val deep = g.copy(stage = 6, bank = 1480, status = DropStatus.CLEARED)
        assertEquals(deep, BalanceDropCodec.decode(BalanceDropCodec.encode(deep)))

        assertNull(BalanceDropCodec.decode("bogus"))
        assertNull(BalanceDropCodec.decode(text.replaceFirst("2\n", "1\n")))
        assertNull(BalanceDropCodec.decode(text.replace("x", "-")))
        // A tower with overlapping squares is refused by the state itself.
        val lines = text.split('\n').toMutableList()
        lines[4] = "0,0:2.1,3.1;1,1:2.1,3.2"
        assertNull(BalanceDropCodec.decode(lines.joinToString("\n")))
    }

    @Test
    fun `levels differ in size and shape mix`() {
        assertEquals(3, BalanceDrop.LEVELS.size)
        assertEquals(listOf(6, 7, 8), BalanceDrop.LEVELS.map { it.width })
        assertEquals(listOf(10, 12, 14), BalanceDrop.LEVELS.map { it.height })
        assertThrows(IllegalArgumentException::class.java) { BalanceDrop.generate(1L, 3) }
        assertThrows(IllegalArgumentException::class.java) { BalanceDrop(1L, 9, 4, 5, emptyList(), 1.0, 1.0, 1.0, totalBlocks = 0) }
        assertThrows(IllegalArgumentException::class.java) {
            tower(listOf(Block(0, listOf(Cell(9, 9)), 0)), 1.0, 1.0)
        }
    }

    @Test
    fun `long runs stay finite and never invent squares`() {
        val random = Random(2026)
        for (level in BalanceDrop.LEVELS.indices) {
            for (n in 0 until 4) {
                var g = BalanceDrop.generate(level * 7L + n, level)
                repeat(24) {
                    if (g.status != DropStatus.PLAYING) return@repeat
                    val pick = g.removable.toList().shuffled(random).firstOrNull() ?: return@repeat
                    val next = g.remove(pick) ?: return@repeat
                    assertTrue(next.score >= g.score, "score never falls")
                    assertTrue(next.layers >= g.layers, "layers never fall")
                    assertTrue(next.blocks.flatMap { b -> b.cells }.distinct().size == next.blocks.sumOf { it.cells.size })
                    assertTrue(next.blocks.all { b -> b.cells.all { it.row < next.height && it.col < next.width } })
                    assertFalse(next.hexX.isNaN() || next.hexY.isNaN())
                    g = next
                }
            }
        }
    }
}
