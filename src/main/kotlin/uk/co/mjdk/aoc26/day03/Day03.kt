package uk.co.mjdk.aoc26.day03

import uk.co.mjdk.aoc.aoc
import java.util.NavigableSet
import java.util.TreeSet

data class Coord(val row: Int, val col: Int) : Comparable<Coord> {
    override fun compareTo(other: Coord): Int = compareValuesBy(this, other, { it.row }, { it.col })

    operator fun plus(other: Coord): Coord = Coord(row + other.row, col + other.col)
    operator fun minus(other: Coord): Coord = Coord(row - other.row, col - other.col)
    // Takes an offset from the topLeft to topRight to an offset from the upper to lower corners
    fun rotated(): Coord = Coord(col, -row)
}

class Board(coords: Collection<Coord>) {
    private val cells: NavigableSet<Coord> = TreeSet(coords)

    operator fun contains(coord: Coord): Boolean = cells.contains(coord)

    fun asSequence(): Sequence<Coord> = cells.asSequence()
    fun remainingInRow(startExclusive: Coord): Sequence<Coord> = cells.subSet(startExclusive, false, Coord(startExclusive.row + 1, 0), false).asSequence()
    fun remaining(startExclusive: Coord): Sequence<Coord> = cells.tailSet(startExclusive, false).asSequence()
}

private fun parse(input: String): Board = input.lineSequence().withIndex().flatMap { (row, line) ->
    line.trim().mapIndexedNotNull { col, c ->
        when(c) {
            '.' -> null
            '#' -> Coord(row, col)
            else -> error("Unrecognised character `$c`")
        }
    }
}.toList().let(::Board)

fun main() = aoc(2026, 3, ::parse) {
    part1 { board ->
        board.asSequence().sumOf { topLeft ->
            board.remainingInRow(topLeft).count { topRight ->
                val width = topRight.col - topLeft.col
                val botRow = topLeft.row + width
                val botLeft = Coord(botRow, topLeft.col)
                val botRight = Coord(botRow, topRight.col)
                botLeft in board && botRight in board
            }
        }
    }

    part2 { board ->
        // ~N^2 but only ~1k coords, so should be fine
        board.asSequence().sumOf { topLeft ->
            board.remaining(topLeft).filter {it.col > topLeft.col}.count { topRight ->
                val topOffset = topRight - topLeft
                val downOffset = topOffset.rotated()
                val botLeft = topLeft + downOffset
                val botRight = topRight + downOffset
                botLeft in board && botRight in board
            }
        }
    }
}
