package uk.co.mjdk.aoc26.day09

import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toPersistentMap
import me.alllex.parsus.parser.*
import me.alllex.parsus.token.literalToken
import me.alllex.parsus.token.regexToken
import uk.co.mjdk.aoc.aoc
import java.util.EnumSet

enum class Direction {
    Up, Right, Down, Left;

    val opposite: Direction
        get() = when (this) {
            Up -> Down
            Down -> Up
            Right -> Left
            Left -> Right
        }
}

enum class Shape(
    val up: Boolean, val right: Boolean, val down: Boolean, val left: Boolean
) {
    UD(true, false, true, false), LR(false, true, false, true), UL(true, false, false, true), UR(
        true,
        true,
        false,
        false
    ),
    DR(false, true, true, false), DL(false, false, true, true);

    init {
        require(listOf(up, right, down, left).count { it } == 2)
    }

    operator fun get(direction: Direction): Boolean = when (direction) {
        Direction.Up -> up
        Direction.Right -> right
        Direction.Down -> down
        Direction.Left -> left
    }

    fun other(direction: Direction): Direction = Direction.entries.first { this[it] && it != direction }

    companion object {
        fun connectingTo(dir1: Direction, dir2: Direction): Shape {
            require(dir1 != dir2)
            return entries.first { it[dir1] && it[dir2] }
        }
    }
}

sealed interface Cell {
    data object Obstruction : Cell
    data object Damaged : Cell
    data class Trace(val shape: Shape) : Cell
}

data class Coord(val row: Int, val col: Int) {
    fun move(direction: Direction): Coord = when (direction) {
        Direction.Up -> Coord(row - 1, col)
        Direction.Right -> Coord(row, col + 1)
        Direction.Down -> Coord(row + 1, col)
        Direction.Left -> Coord(row, col - 1)
    }
}

interface BoardRead {
    val rowRange: IntRange
    val colRange: IntRange
    val coordinatesSeq: Sequence<Coord>

    operator fun contains(coord: Coord): Boolean
    operator fun get(coord: Coord): Cell
}

class Board(initial: List<List<Cell>>) : BoardRead {
    val rows = initial.size
    val cols = initial.first().size

    override val rowRange = 0..<rows
    override val colRange = 0..<cols
    override val coordinatesSeq = sequence {
        rowRange.forEach { row ->
            colRange.forEach { col ->
                yield(Coord(row, col))
            }
        }
    }

    private val cells = initial.onEach { require(it.size == cols) }.flatten().toMutableList()
    private fun Coord.toIdx(): Int = row * cols + col

    override operator fun contains(coord: Coord): Boolean = coord.row in rowRange && coord.col in colRange
    override operator fun get(coord: Coord): Cell {
        require(coord in this) { "$coord is not a valid board coordinate" }
        return cells[coord.toIdx()]
    }

    operator fun set(coord: Coord, cell: Cell) {
        require(coord in this) { "$coord is not a valid board coordinate" }
        cells[coord.toIdx()] = cell
    }
}

fun BoardRead.getOrNull(coord: Coord): Cell? = if (coord in this) get(coord) else null

/**
 * Can the cell at [coord] connect to its [direction]?
 * True/false if known for sure, null if unknown yet.
 * True only implies this cell could connect in that direction, if a matching shape were available there
 */
fun BoardRead.canCellConnectTo(coord: Coord, direction: Direction): Boolean? = when (val c = getOrNull(coord)) {
    null -> false // off the board, can't connect
    is Cell.Obstruction -> false // obstructions don't connect
    is Cell.Damaged -> null // not sure!
    is Cell.Trace -> c.shape[direction]
}

val Coord.costFactor: Long
    get() = row.toLong() + 1L + col.toLong() * 1000L

val Shape.baseCost: Long
    get() = when (this) {
        Shape.UD -> 2
        Shape.LR -> 3
        Shape.UL -> 13
        Shape.UR -> 11
        Shape.DR -> 5
        Shape.DL -> 7
    }

fun BoardRead.render(): String = buildString {
    rowRange.forEach { row ->
        colRange.forEach { col ->
            val coord = Coord(row, col)
            val char = when (val c = this@render[coord]) {
                Cell.Obstruction -> '╳'
                Cell.Damaged -> '·'
                is Cell.Trace -> when (c.shape) {
                    Shape.UD -> '│'
                    Shape.LR -> '─'
                    Shape.UL -> '┘'
                    Shape.UR -> '└'
                    Shape.DR -> '┌'
                    Shape.DL -> '┐'
                }
            }
            append(char)
        }
        appendLine()
    }
}

val BoardRead.totalCost: Long
    get() = coordinatesSeq.sumOf { coord ->
        when (val c = this[coord]) {
            is Cell.Trace -> c.shape.baseCost * coord.costFactor
            else -> 0L
        }
    }

val grammar = object : Grammar<List<List<Cell>>>() {
    val obstruction by literalToken("#").map(Cell.Obstruction)
    val damaged by literalToken(".").map(Cell.Damaged)
    val trace by regexToken("""[-|F7LJ]""").map {
        when (it.text.single()) {
            '-' -> Shape.LR
            '|' -> Shape.UD
            'F' -> Shape.DR
            '7' -> Shape.DL
            'L' -> Shape.UR
            'J' -> Shape.UL
            else -> error(it)
        }.let { Cell.Trace(it) }
    }
    val cell by obstruction or damaged or trace
    val row by oneOrMore(cell)
    val nl by literalToken("\n")
    override val root: Parser<List<List<Cell>>> by separated(row, nl)
}

fun solveFirst(board: Board) {
    // keep iterating through damaged cells and checking until a pass finds no new ones
    do {
        var solved = 0
        board.coordinatesSeq.filter { board[it] == Cell.Damaged }.forEach { coord ->
            val canConnect = EnumSet.noneOf(Direction::class.java)
            val cannotConnect = EnumSet.noneOf(Direction::class.java)

            Direction.entries.forEach { outDir ->
                val targetCoord = coord.move(outDir)
                val testDir = outDir.opposite
                when (board.canCellConnectTo(targetCoord, testDir)) {
                    true -> canConnect.add(outDir)
                    false -> cannotConnect.add(outDir)
                    null -> {}
                }
            }

            val solvedShape = when {
                canConnect.size == 2 -> {
                    val i = canConnect.iterator()
                    Shape.connectingTo(i.next(), i.next())
                }

                cannotConnect.size == 2 -> {
                    val i = EnumSet.complementOf(cannotConnect).iterator()
                    Shape.connectingTo(i.next(), i.next())
                }

                else -> null
            }

            if (solvedShape != null) {
                board[coord] = Cell.Trace(solvedShape)
                solved++
            }
        }
    } while (solved > 0)
}

data class Endpoint(
    val coord: Coord,
    val outDirection: Direction,
) {
    val target: Coord get() = coord.move(outDirection)
}

data class Island(
    val coords: Set<Coord>,
    val connectingEndpoints: Set<Endpoint>,
)

data class SearchState(
    private val originalBoard: BoardRead,
    private val damagedCount: Int,
    val assignments: PersistentMap<Coord, Shape>,
    val connections: PersistentMap<Endpoint, Endpoint>,
) : BoardRead by originalBoard {

    override operator fun get(coord: Coord): Cell = assignments[coord]?.let(Cell::Trace) ?: originalBoard[coord]

    val isComplete: Boolean
        get() = assignments.size == damagedCount && connections.isEmpty()

    fun externalEndpoints(island: Island): Set<Endpoint> = island.connectingEndpoints.filterNot {
        connections.getValue(it) in island.connectingEndpoints
    }.toSet()

    fun possibleShapes(coord: Coord): List<Shape> {
        require(this[coord] == Cell.Damaged)

        return Shape.entries.filter { shape ->
            Direction.entries.all { dir ->
                when (val connects = canCellConnectTo(
                    coord.move(dir), dir.opposite
                )) {
                    null -> true
                    else -> shape[dir] == connects
                }
            }
        }
    }

    fun extensions(endpoint: Endpoint): List<SearchState> = possibleShapes(endpoint.target)
        .mapNotNull { shape ->
            extend(endpoint, shape)
        }

    private fun extend(
        endpoint: Endpoint,
        shape: Shape,
    ): SearchState? {
        val coord = endpoint.target
        val entry = endpoint.outDirection.opposite
        val exit = shape.other(entry)

        val oppositeEnd = connections.getValue(endpoint)
        val newAssignments = assignments.putting(coord, shape)

        // Remove the path that we are extending.
        val remainingConnections = connections.removing(endpoint).removing(oppositeEnd)

        val nextCoord = coord.move(exit)

        val newConnections = when (this[nextCoord]) {
            Cell.Damaged -> {
                // Extend the path, moving one of its endpoints.
                val newEnd = Endpoint(coord, exit)

                remainingConnections.putting(oppositeEnd, newEnd).putting(newEnd, oppositeEnd)
            }

            is Cell.Trace -> {
                val nextEnd = Endpoint(nextCoord, exit.opposite)

                if (nextEnd == oppositeEnd) {
                    // closing an existing path into a loop
                    // only ok if this completes the board
                    if (newAssignments.size != damagedCount || remainingConnections.isNotEmpty()) {
                        return null
                    }

                    remainingConnections
                } else {
                    // Merge two previously separate paths.
                    val otherEnd = connections.getValue(nextEnd)

                    remainingConnections
                        .removing(nextEnd)
                        .removing(otherEnd)
                        .putting(oppositeEnd, otherEnd)
                        .putting(otherEnd, oppositeEnd)
                }
            }

            Cell.Obstruction -> error("Invalid extension")
        }

        return copy(
            assignments = newAssignments,
            connections = newConnections,
        )
    }
}

fun solveIsland(
    state: SearchState,
    island: Island,
): Sequence<SearchState> = sequence {
    if (island.coords.all { it in state.assignments }) {
        yield(state)
        return@sequence
    }

    // Choose the open endpoint with the fewest valid extensions.
    var best: List<SearchState>? = null

    for (endpoint in state.connections.keys) {
        if (endpoint.target !in island.coords) continue

        val extensions = state.extensions(endpoint)

        if (best == null || extensions.size < best.size) {
            best = extensions
        }

        if (extensions.size <= 1) break
    }

    // If there are unassigned cells but no endpoints leading
    // into them, we have stranded part of the island
    best?.forEach { next ->
        yieldAll(solveIsland(next, island))
    }
}

fun solveRemaining(
    state: SearchState,
    remaining: Set<Island>,
): SearchState? {
    if (remaining.isEmpty()) {
        return state.takeIf { it.isComplete }
    }

    val island = remaining.minWith(compareBy<Island> {
        state.externalEndpoints(it).size
    }.thenBy {
        it.coords.size
    })

    val externalCount = state.externalEndpoints(island).size

    // island is entirely disconnected from the rest
    if (externalCount == 0 && remaining.size > 1) {
        return null
    }

    val candidates = solveIsland(state, island).let {
        if (externalCount == 2) {
            // doesn't matter which
            it.take(1)
        } else {
            // don't revisit solutions that leave the rest of the board in the same state
            it.distinctBy { candidate -> candidate.connections }
        }
    }

    val nextRemaining = remaining - island

    return candidates.firstNotNullOfOrNull { next ->
        solveRemaining(next, nextRemaining)
    }
}

fun main() = aoc(2026, 9, grammar) {
    part1 { cells ->
        val board = Board(cells)
        solveFirst(board)
        // calculate cost
        board.totalCost
    }

    part2 { cells ->
        val board = Board(cells)
        solveFirst(board)

        // determine individual islands and endpoints
        val islands = mutableSetOf<Island>()
        run {
            val allEmpty = board.coordinatesSeq.filter { board[it] == Cell.Damaged }.toMutableSet()
            while (allEmpty.isNotEmpty()) {
                val endpoints = mutableSetOf<Endpoint>()
                val seen = mutableSetOf<Coord>()
                val toSearch = linkedSetOf<Coord>()
                toSearch.add(allEmpty.first())
                while (toSearch.isNotEmpty()) {
                    val source = toSearch.removeFirst()
                    seen.add(source)
                    // check for neighbours on the same island
                    // check for endpoints connecting to the island
                    for (dir in Direction.entries) {
                        val target = source.move(dir)
                        if (target in seen) continue
                        when (board.getOrNull(target)) {
                            Cell.Obstruction, null -> continue
                            Cell.Damaged -> toSearch.add(target)
                            is Cell.Trace -> if (board.canCellConnectTo(target, dir.opposite) == true) {
                                endpoints.add(Endpoint(target, dir.opposite))
                            }
                        }
                    }
                }
                allEmpty.removeAll(seen)

                islands.add(
                    Island(
                        seen, endpoints
                    )
                )
            }
        }

        val endpoints = mutableMapOf<Endpoint, Endpoint>()
        run {
            data class Loc(val coord: Coord, val arrivedFrom: Direction, val shape: Shape)

            val remaining = islands.flatMapTo(linkedSetOf()) { it.connectingEndpoints }
            check(remaining.size % 2 == 0)
            while (remaining.isNotEmpty()) {
                val a = remaining.removeFirst()
                var loc = Loc(a.coord, a.outDirection, (board[a.coord] as Cell.Trace).shape)
                while (true) {
                    val nextDir = loc.shape.other(loc.arrivedFrom)
                    val nextCoord = loc.coord.move(nextDir)
                    when (val nextCell = board[nextCoord]) {
                        is Cell.Trace -> {
                            loc = Loc(nextCoord, nextDir.opposite, nextCell.shape)
                        }

                        else -> break
                    }
                }
                val b = Endpoint(loc.coord, loc.shape.other(loc.arrivedFrom))
                check(remaining.remove(b)) { "$b was not a valid endpoint" }
                endpoints[a] = b
                endpoints[b] = a
            }
        }

        val initialState = SearchState(
            originalBoard = board,
            damagedCount = islands.sumOf { it.coords.size },
            assignments = persistentMapOf(),
            connections = endpoints.toPersistentMap(),
        )

        val solution = solveRemaining(initialState, islands) ?: error("No solution found")

        solution.totalCost
    }

}
