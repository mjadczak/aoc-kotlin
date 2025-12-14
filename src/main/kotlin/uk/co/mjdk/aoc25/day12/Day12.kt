package uk.co.mjdk.aoc25.day12

import me.alllex.parsus.parser.*
import me.alllex.parsus.token.*
import uk.co.mjdk.aoc.aoc

enum class Cell {
    Empty,
    Filled,
}

data class Coord(val row: Int, val col: Int)
data class Tile(private val cells: BooleanArray) {
    init {
        require(cells.size == 9)
    }

    val numFilled: Int = cells.count { it }

    constructor(
        row1: List<Cell>,
        row2: List<Cell>,
        row3: List<Cell>
    ) : this((row1 + row2 + row3).map {
        when (it) {
            Cell.Empty -> false
            Cell.Filled -> true
        }
    }.toBooleanArray())

    operator fun get(row: Int, col: Int): Cell {
        require(row in 0..<3)
        require(col in 0..<3)
        return if (cells[row * 3 + col]) Cell.Filled else Cell.Empty
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is Tile) return false
        return cells.contentEquals(other.cells)
    }

    override fun hashCode(): Int {
        return cells.contentHashCode()
    }
}

data class Region(val width: Int, val height: Int) {
    val area: Int
        get() = width * height
}

data class Problem(val region: Region, val desiredNumbers: Map<Int, Int>)

data class Input(
    val tiles: Map<Int, Tile>,
    val problems: List<Problem>,
) {
    init {
        require(problems.all { p ->
            tiles.keys.containsAll(p.desiredNumbers.keys)
        })
    }
}

val grammar = object : Grammar<Input>() {
    val hash by literalToken("#").map { Cell.Filled }
    val dot by literalToken(".").map { Cell.Empty }
    val cell by hash or dot
    val int by regexToken("\\d+").map { it.text.toInt() }
    val x by literalToken("x")
    val region by int and -x and int map { (w, h) -> Region(w, h) }
    val colon by literalToken(":")
    val nl by literalToken("\n")
    val space by literalToken(" ")

    val index by int and -colon and -nl
    val cellRow by repeated(cell, 3, 3) and -nl;
    val tile by index and repeated(cellRow, 3, 3) and -nl map { (idx, cells) ->
        val (r1, r2, r3) = cells
        idx to Tile(r1, r2, r3)
    }

    val problem by region and -colon and oneOrMore(-space and int) and -nl map { (region, tiles) ->
        Problem(
            region,
            tiles.mapIndexedNotNull { index, numTile ->
                if (numTile == 0) null else index to numTile
            }.toMap()
        )
    }

    override val root by oneOrMore(tile) and oneOrMore(problem) map { (tiles, problems) ->
        Input(
            tiles.toMap(),
            problems
        )
    }
}

fun main() = aoc(2025, 12, grammar, trimString = false) {
    part1 { input ->
        // reject regions that definitely don't fit:
        val maybeRegions = input.problems.filter { problem ->
            problem.desiredNumbers.entries.sumOf { (tileIdx, numTimes) -> input.tiles[tileIdx]!!.numFilled * numTimes } <= problem.region.area
        }
        // this turns out to be enough?
        maybeRegions.size
    }
}
