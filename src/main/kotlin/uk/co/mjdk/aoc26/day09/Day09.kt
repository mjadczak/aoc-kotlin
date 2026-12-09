package uk.co.mjdk.aoc26.day09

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
    val up: Boolean,
    val right: Boolean,
    val down: Boolean,
    val left: Boolean
) {
    UD(true, false, true, false),
    LR(false, true, false, true),
    UL(true, false, false, true),
    UR(true, true, false, false),
    DR(false, true, true, false),
    DL(false, false, true, true);

    init {
        require(listOf(up, right, down, left).count { it } == 2)
    }

    operator fun get(direction: Direction): Boolean = when (direction) {
        Direction.Up -> up
        Direction.Right -> right
        Direction.Down -> down
        Direction.Left -> left
    }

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

class Board(initial: List<List<Cell>>) {
    val rows = initial.size
    val cols = initial.first().size

    val rowRange = 0..<rows
    val colRange = 0..<cols
    val coordinatesSeq = sequence {
        rowRange.forEach { row ->
            colRange.forEach { col ->
                yield(Coord(row, col))
            }
        }
    }

    private val cells = initial.onEach { require(it.size == cols) }.flatten().toMutableList()
    private fun Coord.toIdx(): Int = row * cols + col

    operator fun contains(coord: Coord): Boolean = coord.row in rowRange && coord.col in colRange
    operator fun get(coord: Coord): Cell {
        require(coord in this) { "$coord is not a valid board coordinate" }
        return cells[coord.toIdx()]
    }

    fun getOrNull(coord: Coord): Cell? = if (coord in this) get(coord) else null

    operator fun set(coord: Coord, cell: Cell) {
        require(coord in this) { "$coord is not a valid board coordinate" }
        cells[coord.toIdx()] = cell
    }
}

/**
 * Can the cell at [coord] connect to its [direction]?
 * True/false if known for sure, null if unknown yet.
 * True only implies this cell could connect in that direction, if a matching shape were available there
 */
fun Board.canCellConnectTo(coord: Coord, direction: Direction): Boolean? = when (val c = getOrNull(coord)) {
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

fun Board.render(): String = buildString {
    rowRange.forEach { row ->
        colRange.forEach { col ->
            val coord = Coord(row, col)
            val char = when (val c = this@render[coord]) {
                Cell.Obstruction -> '#'
                Cell.Damaged -> '.'
                is Cell.Trace -> when (c.shape) {
                    Shape.UD -> '|'
                    Shape.LR -> '-'
                    Shape.UL -> 'J'
                    Shape.UR -> 'L'
                    Shape.DR -> 'F'
                    Shape.DL -> '7'
                }
            }
            append(char)
        }
        appendLine()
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

fun main() = aoc(2026, 9, grammar) {
    part1 { cells ->
        val board = Board(cells)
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

        // calculate cost

        board.coordinatesSeq.sumOf { coord ->
            when (val c = board[coord]) {
                is Cell.Trace -> c.shape.baseCost * coord.costFactor
                else -> 0L
            }
        }
    }
}
