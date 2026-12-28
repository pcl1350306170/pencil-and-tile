package com.simplegamegen.sudoku.physics

import com.simplegamegen.sudoku.solver.checkpoint
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.random.Random

/** One square of a block. Row 0 is the top row; [BalanceDrop.height] is the base line. */
data class Cell(val row: Int, val col: Int)

/** A rigid blob of one to four squares. Tapping it takes the whole thing away. */
data class Block(val id: Int, val cells: List<Cell>, val color: Int)

enum class DropStatus { PLAYING, CLEARED, LOST }

/** A level preset: tower size, how solid it is packed, and which shapes may appear. */
data class DropLevel(val width: Int, val height: Int, val fill: Int, val shapes: List<List<Pair<Int, Int>>>)

/**
 * Balance drop: a hexagon rests on a tower of stacked blocks. Tap an exposed block to remove it;
 * whatever lost its support sinks a row at a time and the hexagon rolls toward the gap. Dig a
 * shaft all the way down to the base without letting the hexagon roll off the side.
 *
 * Getting the ball down clears the stage rather than ending the run: the points go into [bank] and
 * a taller, wider tower is dealt for the next [stage]. Only a ball that rolls off finishes the run.
 *
 * The simulation is discrete and deterministic — an integer grid, a fixed time step — so a tower
 * can be seeded, saved, undone and replayed exactly like every other game here.
 */
data class BalanceDrop(
    val seed: Long,
    val level: Int,
    val width: Int,
    val height: Int,
    val blocks: List<Block>,
    val hexX: Double,
    val hexY: Double,
    val startY: Double,
    val vx: Double = 0.0,
    val vy: Double = 0.0,
    val score: Int = 0,
    val layers: Int = 1,
    val moves: Int = 0,
    val totalBlocks: Int,
    val status: DropStatus = DropStatus.PLAYING,
    val lastGain: Int = 0,
    val lastPerfect: Boolean = false,
    val lastFell: Int = 0,
    val stage: Int = 1,
    val bank: Int = 0,
) {
    init {
        require(level in LEVELS.indices) { "unknown level $level" }
        require(stage >= 1) { "stages count up from one" }
        require(bank >= 0 && score >= 0) { "points can't be negative" }
        require(width > 1 && height > 1) { "the tower needs a size" }
        require(blocks.map { it.id }.distinct().size == blocks.size) { "block ids must be unique" }
        require(blocks.sumOf { it.cells.size } == blocks.flatMap { it.cells }.distinct().size) { "blocks can't share a square" }
        require(blocks.all { b -> b.cells.isNotEmpty() && b.cells.all { it.row in 0 until height && it.col in 0 until width } }) {
            "every block needs squares inside the tower"
        }
    }

    /** Which block owns a square, if any. */
    private val placed: Map<Cell, Block> by lazy {
        buildMap { blocks.forEach { b -> b.cells.forEach { put(it, b) } } }
    }

    /** The block covering a square, for turning a tap into a move. */
    fun blockAt(row: Int, col: Int): Int? = placed[Cell(row, col)]?.id

    /** Everything earned this run: the cleared stages plus the one still in play. */
    val total: Int get() = bank + score

    /** The row the surface shows in [col]. Columns outside the tower report [height] plus a margin. */
    fun topRow(col: Int): Int {
        if (col < 0 || col >= width) return height + 60
        for (row in 0 until height) if (placed.containsKey(Cell(row, col))) return row
        return height
    }

    private fun topAt(x: Double): Int = topRow(floor(x).toInt())

    /** The columns the flat bottom face actually covers; columns outside the tower hold nothing. */
    private fun faces(x: Double): List<Int> =
        (floor(x - HEX_FACE).toInt()..floor(x + HEX_FACE).toInt()).filter { it in 0 until width }

    /**
     * The centre height the surface would hold the hexagon at. It follows the *highest* column its
     * face spans, so it can never sink through a block; a column dug out from under one corner then
     * tilts it that way and it rolls in, rather than hovering over the hole on a single column.
     */
    private fun restY(x: Double): Double {
        val cols = faces(x)
        if (cols.isEmpty()) return (height + FALL_OUT + 2.0)
        return cols.minOf { topRow(it) }.toDouble() - HEX_RADIUS
    }

    /** Does any part of the face still reach the tower? Past its edges it falls freely. */
    private fun afloat(x: Double): Boolean = faces(x).isNotEmpty()

    /** A block may be tapped when one of its squares touches open air above or to the side. */
    fun exposed(block: Block): Boolean = block.cells.any { c ->
        !placed.containsKey(Cell(c.row - 1, c.col)) || !placed.containsKey(Cell(c.row, c.col - 1)) ||
            !placed.containsKey(Cell(c.row, c.col + 1))
    }

    /** Blocks the player can tap right now. */
    val removable: Set<Int> get() = if (status == DropStatus.PLAYING) blocks.filter { exposed(it) }.map { it.id }.toSet() else emptySet()

    /**
     * Which blocks a tap on [id] would set moving, and by how many rows. The screen shakes these
     * before the real collapse; empty for a block that supports nothing.
     */
    fun wouldFall(id: Int): Map<Int, Int> {
        if (id !in removable) return emptyMap()
        var s = copy(blocks = blocks.filterNot { it.id == id })
        var guard = 2
        while (guard-- > 0) {
            val tipped = s.tipRound()
            val round = tipped.first.collapseRound()
            s = round.first
            if (!tipped.second && !round.second) break
        }
        val moved = HashMap<Int, Int>()
        for (block in s.blocks) {
            val was = blocks.firstOrNull { it.id == block.id } ?: continue   // broken-off pieces are new
            val rows = block.cells.minOf { it.row } - was.cells.minOf { it.row }
            if (rows != 0 || block.cells.toSet() != was.cells.toSet()) moved[block.id] = rows.coerceAtLeast(1)
        }
        return moved
    }

    /** Where a block started, where its swing left it, the corner it turned on and how far. */
    data class Topple(
        val origin: List<Cell>, val swing: List<Cell>, val pivot: Cell, val dir: Int, val turn: Int,
    )

    /**
     * Which blocks swung between [previous] and now, replaying the settling pass by pass so a block
     * that had to sink a row before it could tip is still caught. The screen turns each one about its
     * own corner instead of teleporting it. Blocks that only sank straight down are left out.
     */
    fun topplesSince(previous: BalanceDrop): Map<Int, Topple> {
        if (previous.seed != seed || previous.blocks == blocks) return emptyMap()
        // The two states also differ by the block that was tapped out. Replay from after that, or the
        // tower reads as already settled on the very first pass and nothing ever appears to swing.
        val gone = previous.blocks.map { it.id }.toSet() - blocks.map { it.id }.toSet()
        val out = HashMap<Int, Topple>()
        var s = previous.copy(blocks = previous.blocks.filterNot { it.id in gone })
        var guard = MAX_TICKS
        while (guard-- > 0) {
            val move = s.nextSwing()
            if (move != null) {
                out[move.into.id] = Topple(move.moving, move.into.cells, move.pivot, move.dir, move.turn)
                s = s.tipRound().first
            }
            val round = s.collapseRound()
            if (move == null && !round.second) break
            s = round.first
            if (s.blocks == blocks) break
        }
        return out
    }

    /** The square directly under [cell], or null when something holds the block there. */
    private fun held(block: Block, cell: Cell, grid: Map<Cell, Int>): Boolean {
        val below = Cell(cell.row + 1, cell.col)
        if (below.row >= height) return true
        val owner = grid[below]
        return owner != null && owner != block.id
    }

    /**
     * One gravity pass: each block with nothing under it sinks a single row, bottom-most first.
     * Returns the new tower and whether anything moved.
     */
    private fun collapseRound(): Pair<BalanceDrop, Boolean> {
        val grid = HashMap<Cell, Int>()
        blocks.forEach { b -> b.cells.forEach { grid[it] = b.id } }
        val sunk = HashMap<Int, Block>()
        for (block in blocks.sortedByDescending { it.cells.maxOf { c -> c.row } }) {
            if (block.cells.any { held(block, it, grid) }) continue
            val dropped = block.cells.map { Cell(it.row + 1, it.col) }
            if (dropped.any { grid.containsKey(it) && grid.getValue(it) != block.id }) continue
            block.cells.forEach { grid.remove(it) }
            dropped.forEach { grid[it] = block.id }
            sunk[block.id] = block.copy(cells = dropped.sortedWith(compareBy({ it.row }, { it.col })))
        }
        if (sunk.isEmpty()) return this to false
        return copy(blocks = blocks.map { sunk[it.id] ?: it }, lastFell = sunk.size) to true
    }

    /** The square a block would turn over, the way it tips, and the squares that hang past it. */
    private data class Lean(val pivot: Cell, val dir: Int, val hanging: List<Cell>)

    /**
     * The lean a block takes once its weight sits outside the columns still holding it. Null while
     * every column is supported, and null when the weight balances between two supports — that is
     * what lets a plank bridge a hole it spans.
     */
    private fun Block.lean(grid: Map<Cell, Int>): Lean? {
        val bottoms = cells.groupBy { it.col }.mapValues { e -> e.value.maxOf { it.row } }
        val foot = bottoms.filter { (col, low) ->
            val below = Cell(low + 1, col)
            below.row >= height || (grid[below] != null && grid[below] != id)
        }.keys.sorted()
        if (foot.isEmpty() || foot.size == bottoms.size) return null
        val past = cells.filter { it.col > foot.max() }.sumOf { it.col - foot.max() }
        val back = cells.filter { it.col < foot.min() }.sumOf { foot.min() - it.col }
        val dir = if (past >= back) 1 else -1
        val pivotCol = if (dir > 0) foot.max() else foot.min()
        val hanging = cells.filter { if (dir > 0) it.col > pivotCol else it.col < pivotCol }
        if (hanging.isEmpty() || (if (dir > 0) past else back) == 0) return null
        return Lean(Cell(bottoms.getValue(pivotCol), pivotCol), dir, hanging)
    }

    /**
     * A quarter turn about the outer corner of [pivot] — clockwise for a positive [dir]. The pivot
     * square itself swings clear instead of staying put, which is what lets the arm come down the
     * side of the support holding it rather than through it. Null when the turned shape would leave
     * the tower or land on another block.
     */
    private fun Block.rotated(pivot: Cell, dir: Int): Block? {
        val turned = cells.map { c ->
            if (dir > 0) Cell(pivot.row + (c.col - pivot.col), pivot.col + 1 + (pivot.row - c.row))
            else Cell(pivot.row + (pivot.col - c.col), pivot.col - 1 + (pivot.row - c.row))
        }
        if (turned.size != turned.distinct().size) return null
        if (turned.any { it.row !in 0 until height || it.col !in 0 until width }) return null
        return copy(cells = turned.sortedWith(compareBy({ it.row }, { it.col })))
    }

    /** Slides the whole block one row down and one column towards the gap. Null when that is out. */
    private fun Block.slid(dir: Int): Block? {
        val moved = cells.map { Cell(it.row + 1, it.col + dir) }
        if (moved.any { it.row !in 0 until height || it.col !in 0 until width }) return null
        return copy(cells = moved.sortedWith(compareBy({ it.row }, { it.col })))
    }

    /** Does the block sit on empty squares, ignoring its own [except]? */
    private fun Block.freeOf(grid: Map<Cell, Int>, except: Int): Boolean =
        cells.all { grid[it] == null || grid[it] == except }

    /**
     * A topple waiting to happen: the squares that swing, what the block leaves behind, where the
     * squares land, the corner they turn on and how far. A block with room swings a quarter turn onto
     * the corner it tips over; failing that it slides down into the gap; failing that the hanging
     * squares come off as a piece of their own, which gets its own chance to turn.
     */
    private data class Swing(
        val from: Int, val moving: List<Cell>, val stays: Block?, val into: Block,
        val pivot: Cell, val dir: Int, val turn: Int,
    )

    private fun nextSwing(): Swing? {
        val grid = HashMap<Cell, Int>()
        blocks.forEach { b -> b.cells.forEach { grid[it] = b.id } }
        val order = compareByDescending<Block> { it.cells.maxOf { c -> c.row } }.thenBy { it.id }
        for (block in blocks.sortedWith(order)) {
            val lean = block.lean(grid) ?: continue
            val turned = block.rotated(lean.pivot, lean.dir)?.takeIf { it.freeOf(grid, block.id) }
            if (turned != null) return Swing(block.id, block.cells, null, turned, lean.pivot, lean.dir, 90)
            val slid = block.slid(lean.dir)?.takeIf { it.freeOf(grid, block.id) }
            if (slid != null) return Swing(block.id, block.cells, null, slid, lean.pivot, lean.dir, 45)
            if (lean.hanging.size >= block.cells.size) return null
            // No room for the whole plank: cut the arm off and let it go over on its own. Only the
            // hanging squares move, so the screen must not redraw the part that stays where it is.
            val stays = block.copy(cells = (block.cells - lean.hanging.toSet())
                .sortedWith(compareBy({ it.row }, { it.col })))
            val arm = Block(-1, lean.hanging.sortedWith(compareBy({ it.row }, { it.col })), block.color)
            val cleared = HashMap(grid)
            block.cells.forEach { cleared.remove(it) }
            stays.cells.forEach { cleared[it] = block.id }
            val flipped = arm.rotated(lean.pivot, lean.dir)?.takeIf { s -> s.cells.all { !cleared.containsKey(it) } }
            return Swing(block.id, arm.cells, stays,
                Block(blocks.maxOf { it.id } + 1, flipped?.cells ?: arm.cells, block.color),
                lean.pivot, lean.dir, if (flipped != null) 90 else 0)
        }
        return null
    }

    /** One toppling pass, at most one block. Nothing is left balanced on thin air. */
    private fun tipRound(): Pair<BalanceDrop, Boolean> {
        val move = nextSwing() ?: return this to false
        val rebuilt = if (move.stays == null) blocks.map { if (it.id == move.from) move.into else it } else
            blocks.flatMap { if (it.id == move.from) listOf(move.stays, move.into) else listOf(it) }
        return copy(blocks = rebuilt) to true
    }

    /**
     * One step of the hexagon: it accelerates down the slope between its two contact points, is
     * slowed by friction, rides down steps and stops against walls it cannot climb.
     */
    private fun rollStep(): BalanceDrop {
        if (status != DropStatus.PLAYING) return this
        if (!afloat(hexX)) return freeFall()
        // The two bottom corners decide which way it tips and how hard; outside the tower they read
        // an abyss, which is what sends it rolling off the edge.
        val left = topAt(hexX - HEX_FACE)
        val right = topAt(hexX + HEX_FACE)
        var velocity = (vx + GRAVITY * ((right - left) / (2 * HEX_FACE)) * DT) / (1 + HEX_FRICTION * DT)
        if (left == right && abs(velocity) < REST_SPEED) velocity = 0.0
        val x = hexX + velocity * DT
        val surface = restY(x)
        if (surface < hexY - 0.0001) {
            // The next square is taller than the hexagon: it leans on the wall and stops there.
            return copy(vx = 0.0)
        }
        return copy(hexX = x, hexY = surface, vx = velocity, vy = 0.0)
    }

    /** Gone past the tower's edge: it drops, and the run ends once it leaves the screen. */
    private fun freeFall(): BalanceDrop {
        val velocity = vy + GRAVITY * DT
        val y = hexY + velocity * DT
        val x = hexX + vx * DT
        return if (y > height + FALL_OUT) copy(hexX = x, hexY = y, vx = vx, vy = velocity, status = DropStatus.LOST)
        else copy(hexX = x, hexY = y, vx = vx, vy = velocity)
    }

    /** Runs gravity and rolling until everything stands still, then scores the drop. */
    fun settled(): BalanceDrop {
        var s = this
        var quiet = 0
        var tick = 0
        while (tick < MAX_TICKS && s.status == DropStatus.PLAYING) {
            val tipped = s.tipRound()
            val round = tipped.first.collapseRound()
            val before = round.first
            val after = before.rollStep()
            val still = !tipped.second && !round.second &&
                abs(after.hexX - before.hexX) < 0.001 && abs(after.hexY - before.hexY) < 0.001
            s = after
            tick++
            if (still) { quiet++; if (quiet >= REST_TICKS) break } else quiet = 0
        }
        if (s.status != DropStatus.PLAYING) return s
        if (tick >= MAX_TICKS) s = s.copy(vx = 0.0, vy = 0.0)
        return s.scoreDrop()
    }

    /** Layer and centre bonuses, and the stage clear when the hexagon comes to rest on the base. */
    private fun scoreDrop(): BalanceDrop {
        // Count layers in whole rows from the surface it rests on: subtracting the saved centre
        // heights would lose a layer to binary rounding whenever the radius isn't an exact float.
        val rest = faces(hexX).minOfOrNull { topRow(it) } ?: return this
        val start = (startY + HEX_RADIUS).roundToInt().coerceAtLeast(0)
        val reached = 1 + (rest - start).coerceAtLeast(0)
        val gained = (reached - layers).coerceAtLeast(0)
        val centreHit = gained > 0 && abs(hexX - centre()) <= PERFECT
        val bonus = gained * LAYER_POINTS + if (centreHit) PERFECT_POINTS else 0
        val landed = afloat(hexX) && abs(restY(hexX) - hexY) < 0.02 &&
            faces(hexX).minOf { topRow(it) } >= height
        return copy(
            layers = layers + gained,
            score = score + bonus,
            lastGain = bonus,
            lastPerfect = centreHit,
            status = if (landed && status == DropStatus.PLAYING) DropStatus.CLEARED else status,
        )
    }

    /** The tower's centre line: where a hexagon sits perfectly. */
    fun centre(): Double = width / 2.0

    /**
     * Takes a cleared stage onward: the stage score joins the bank with a clear bonus, and a taller
     * tower is dealt with the hexagon back on top. The next seed is derived arithmetically, so one
     * run always replays the same sequence of towers and undo can walk back across the boundary.
     */
    fun nextStage(): BalanceDrop {
        require(status == DropStatus.CLEARED) { "only a cleared stage advances" }
        val next = generate(seed * 6364136223846793005L + stage * 1442695040888963407L, level, stage + 1)
        return next.copy(stage = stage + 1, bank = bank + score + CLEAR_POINTS)
    }

    /** Takes [id] away and lets the tower answer. Null when it can't be tapped. */
    fun remove(id: Int): BalanceDrop? {
        if (status != DropStatus.PLAYING) return null
        val block = blocks.firstOrNull { it.id == id } ?: return null
        if (!exposed(block)) return null
        return copy(
            blocks = blocks.filterNot { it.id == id },
            moves = moves + 1,
            score = score + BLOCK_POINTS,
            lastGain = BLOCK_POINTS,
            lastPerfect = false,
            lastFell = 0,
        ).settled()
    }

    /** Rows each block sank since [previous], so the screen can animate the collapse. */
    fun dropsSince(previous: BalanceDrop): Map<Int, Int> = blocks.mapNotNull { b ->
        val was = previous.blocks.firstOrNull { it.id == b.id } ?: return@mapNotNull null
        val rows = b.cells.minOf { it.row } - was.cells.minOf { it.row }
        if (rows == 0) null else b.id to rows
    }.toMap()

    /**
     * The block to tap next: dig under the hexagon first, then toward the middle, and leave the
     * outermost columns standing so the hexagon can't roll off. Doubles as the in-game hint.
     */
    fun dig(): Int? {
        val column = floor(hexX).toInt().coerceIn(0, width - 1)
        val canTap = blocks.filter { exposed(it) }
        val inward = if (column < width / 2) 1 else -1
        val order = listOf(0, inward, -inward, 2 * inward, 1, -1, 3 * inward, 2, -2)
        for (step in order) {
            val c = column + step
            if (c !in 1 until width - 1) continue
            val pick = canTap.filter { b -> b.cells.any { it.col == c } }
                .maxByOrNull { it.cells.maxOf { cell -> cell.row } }
            if (pick != null) return pick.id
        }
        return canTap.filter { b -> b.cells.none { it.col == 0 || it.col == width - 1 } }.minByOrNull { it.id }?.id
            ?: canTap.minByOrNull { it.id }?.id
    }

    companion object {
        /**
         * Hexagon size in squares. [HEX_RADIUS] is the apothem — the distance from the centre to the
         * middle of a flat face, so it is also how far the centre floats above the tower. A flat face
         * is [HEX_FACE] wide on either side of the centre, which is where the tower pushes it up.
         */
        const val HEX_RADIUS = 0.9

        /** Half the flat face: corner distance is radius / cos 30°, and a corner sits at half that. */
        const val HEX_FACE = 0.52

        const val GRAVITY = 16.0
        const val HEX_FRICTION = 3.4
        const val DT = 1.0 / 60
        const val REST_SPEED = 0.02
        const val REST_TICKS = 10
        const val MAX_TICKS = 260
        const val FALL_OUT = 1.6

        const val BLOCK_POINTS = 10
        const val LAYER_POINTS = 50
        const val PERFECT_POINTS = 20

        /** How close to the centre line counts as a perfect drop, in squares. */
        const val PERFECT = 0.25

        private val Square = listOf(listOf(0 to 0, 0 to 1, 1 to 0, 1 to 1))
        private val Row3 = listOf(listOf(0 to 0, 0 to 1, 0 to 2))
        private val Corner = listOf(listOf(0 to 0, 1 to 0, 1 to 1), listOf(0 to 0, 0 to 1, 1 to 1))
        private val Row4 = listOf(listOf(0 to 0, 0 to 1, 0 to 2, 0 to 3))
        private val Tee = listOf(listOf(0 to 0, 0 to 1, 0 to 2, 1 to 1))
        private val Skew = listOf(listOf(0 to 0, 0 to 1, 1 to 1, 1 to 2), listOf(0 to 0, 1 to 0, 1 to 1, 2 to 1))

        /** Every shape is anchored on its own top-left square, so merging can never drop a square. */
        private fun anchored(shape: List<Pair<Int, Int>>): Boolean = shape.contains(0 to 0)

        /** Easy stands in neat blocks; the harder levels are taller and packed with shapes that tip. */
        val LEVELS = listOf(
            DropLevel(6, 10, 78, Square + Row3 + Corner),
            DropLevel(7, 12, 70, Square + Row3 + Corner + Row4 + Tee),
            DropLevel(8, 14, 64, Square + Row3 + Corner + Row4 + Tee + Skew),
        )

        /** Shapes the later stages pick up: a four bar, an off-balance T, then an S that tips. */
        private val GROWTH = listOf(Row4, Tee, Skew)

        const val MAX_WIDTH = 10
        const val MAX_HEIGHT = 22
        const val MIN_FILL = 52

        /** Points for getting the ball home, on top of whatever the stage scored. */
        const val CLEAR_POINTS = 100

        /**
         * The tower a stage deals out: one row taller each stage, a column wider every three, packed
         * a little looser as it climbs and taking on shapes that tip. The caps keep any one stage on
         * a single screen and the generator quick.
         */
        fun specFor(setting: Int, stage: Int): DropLevel {
            require(setting in LEVELS.indices && stage >= 1)
            val base = LEVELS[setting]
            val up = stage - 1
            return DropLevel(
                width = (base.width + up / 3).coerceAtMost(MAX_WIDTH),
                height = (base.height + up).coerceAtMost(MAX_HEIGHT),
                fill = (base.fill - up).coerceAtLeast(MIN_FILL),
                shapes = base.shapes + GROWTH.take(up / 2).flatten(),
            )
        }

        /** Builds a tower that stands still on its own and can actually be solved. */
        fun generate(seed: Long, setting: Int, stage: Int = 1): BalanceDrop {
            require(setting in LEVELS.indices && stage >= 1)
            for (try_ in 0 until 200) build(seed + try_ * 7_919L, setting, stage).board?.let { return it }
            error("Couldn't build a Balance drop tower for setting $setting stage $stage")
        }

        /** One build, then the same checks the generator makes. Null board means "try again". */
        fun attempt(seed: Long, setting: Int, stage: Int = 1): BalanceDrop? = build(seed, setting, stage).board

        private fun build(seed: Long, setting: Int, stage: Int): Trace {
            checkpoint()
            val spec = specFor(setting, stage)
            val random = Random(seed)
            val w = spec.width
            val h = spec.height

            // A skyline of solid columns: no ceilings, no buried holes.
            val heights = IntArray(w)
            var cur = h * 3 / 4
            for (c in 0 until w) {
                cur = (cur + random.nextInt(-2, 3)).coerceIn(h / 3, h - 1)
                heights[c] = cur
            }
            val middle = w / 2
            val top = heights.max()
            if (top < 4) return Trace(null, "flat")
            heights[middle] = top
            heights[middle + 1] = top
            if (middle > 0) heights[middle - 1] = maxOf(heights[middle - 1], top - 1)
            if (middle + 2 < w) heights[middle + 2] = maxOf(heights[middle + 2], top - 1)

            val cells = mutableSetOf<Cell>()
            for (c in 0 until w) {
                val surface = h - heights[c]
                val thin = random.nextInt(100) >= spec.fill
                val from = if (thin) (surface + 1 + random.nextInt(2)).coerceAtMost(h - 1) else surface
                for (row in from until h) cells += Cell(row, c)
            }
            // Keep the hexagon's plateau solid.
            for (c in middle..middle + 1) for (row in h - top until h) cells += Cell(row, c)

            // Merge the skyline squares into blocks of one to four squares.
            val used = mutableSetOf<Cell>()
            val blocks = mutableListOf<Block>()
            var id = 0
            for (cell in cells.sortedWith(compareBy({ it.row }, { it.col }))) {
                if (cell in used) continue
                val shape = spec.shapes.filter { anchored(it) }.shuffled(random)
                    .map { s -> s.map { Cell(cell.row + it.first, cell.col + it.second) } }
                    .firstOrNull { s -> s.all { it in cells && it !in used } } ?: listOf(cell)
                used += shape
                // Coloured by the row it starts on, so the tower reads as bands and the eye can
                // tell one layer from the next; a broken-off piece keeps its parent's colour.
                blocks += Block(id++, shape.sortedWith(compareBy({ it.row }, { it.col })), shape.minOf { it.row } % COLORS)
            }
            if ((cells - used).isNotEmpty()) return Trace(null, "orphan")

            val plate = (h - top).toDouble() - HEX_RADIUS
            val board = BalanceDrop(
                seed = seed, level = setting, stage = stage, width = w, height = h, blocks = blocks,
                hexX = middle + 1.0, hexY = plate, startY = plate,
                totalBlocks = blocks.size,
            )

            // It must start still, and a plain dig must be able to deliver the hexagon.
            val still = board.settled()
            if (still.status != DropStatus.PLAYING) return Trace(null, "drift:${still.status}", board)
            if (abs(still.hexX - board.hexX) > 0.01 || abs(still.hexY - board.hexY) > 0.01) return Trace(null, "moved", board)
            if (still.blocks != board.blocks) return Trace(null, "sank", board)
            val run = board.playOut()
            return if (run == DropStatus.CLEARED) Trace(board, "ok", board) else Trace(null, "dig:$run", board)
        }

        /** What the last build attempt decided, for tests and diagnostics. */
        data class Trace(val board: BalanceDrop?, val why: String, val raw: BalanceDrop? = null)

        /** Builds once and reports why it was accepted or dropped. */
        fun probe(seed: Long, setting: Int, stage: Int = 1): Trace = build(seed, setting, stage)

        /**
         * Runs the obvious strategy — always undercut the column the hexagon sits on — and reports
         * how the tower ended. A board the greedy dig can deliver counts as solvable.
         */
        fun BalanceDrop.playOut(): DropStatus {
            var s = this
            var guard = totalBlocks + 2
            while (s.status == DropStatus.PLAYING && guard-- > 0) {
                val pick = s.dig() ?: break
                s = s.remove(pick) ?: break
            }
            return s.status
        }

        /** Colour bands, one per row, cycled down the tower. */
        const val COLORS = 6
    }
}

/** Versioned text save: the tower, the hexagon, the score and how far the run has climbed. */
object BalanceDropCodec {
    fun encode(g: BalanceDrop): String = listOf(
        "2", g.seed.toString(), g.level.toString(), "${g.width}x${g.height}",
        g.blocks.joinToString(";") { b -> "${b.id},${b.color}:" + b.cells.joinToString(",") { c -> "${c.row}.${c.col}" } },
        "${g.hexX},${g.hexY},${g.vx},${g.vy},${g.startY}",
        "${g.score},${g.layers},${g.moves},${g.totalBlocks},${g.status.name},${g.lastGain},${g.lastPerfect},${g.lastFell},${g.stage},${g.bank}",
    ).joinToString("\n")

    fun decode(text: String): BalanceDrop? = try {
        val lines = text.split('\n')
        require(lines.size == 7 && lines[0] == "2")
        val size = lines[3].split('x')
        val ball = lines[5].split(',')
        val tally = lines[6].split(',')
        require(tally.size == 10)
        BalanceDrop(
            seed = lines[1].toLong(), level = lines[2].toInt(),
            width = size[0].toInt(), height = size[1].toInt(),
            blocks = if (lines[4].isEmpty()) emptyList() else lines[4].split(';').map { part ->
                val head = part.substringBefore(':')
                val cells = part.substringAfter(':').split(',').map { Cell(it.substringBefore('.').toInt(), it.substringAfter('.').toInt()) }
                Block(head.substringBefore(',').toInt(), cells, head.substringAfter(',').toInt())
            },
            hexX = ball[0].toDouble(), hexY = ball[1].toDouble(), vx = ball[2].toDouble(), vy = ball[3].toDouble(),
            startY = ball[4].toDouble(),
            score = tally[0].toInt(), layers = tally[1].toInt(), moves = tally[2].toInt(),
            totalBlocks = tally[3].toInt(), status = DropStatus.valueOf(tally[4]),
            lastGain = tally[5].toInt(), lastPerfect = tally[6].toBoolean(), lastFell = tally[7].toInt(),
            stage = tally[8].toInt(), bank = tally[9].toInt(),
        )
    } catch (_: Exception) {
        null
    }
}
