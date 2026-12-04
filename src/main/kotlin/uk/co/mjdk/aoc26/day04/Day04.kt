package uk.co.mjdk.aoc26.day04

import me.alllex.parsus.parser.Grammar
import me.alllex.parsus.parser.*
import me.alllex.parsus.token.regexToken
import me.alllex.parsus.token.literalToken
import uk.co.mjdk.aoc.aoc
import java.util.Optional
import kotlin.jvm.optionals.getOrNull

enum class Colour(val char: Char) {
    Red('r'),
    Orange('o'),
    Yellow('y'),
    Green('g'),
    Blue('b'),
    Violet('v');
}

data class Problem(val length: Int, val entries: List<Entry>) {
    data class Entry(val index: Int, val colour: Colour)
}

class BarcodeVerifier(val length: Int, val period: Int) {
    init {
        require(period >= 0) { "period must be positive: $period" }
        require(period <= length) { "period must be smaller than $length" }
    }

    private val assignments: MutableList<Colour?> = MutableList(period) { null }

    fun tryAssign(index: Int, colour: Colour): Boolean {
        require(index < length) { "index must be smaller than $length" }
        require(index >= 0) { "index must >= 0" }
        val repIdx = index % period
        return if (assignments[repIdx] == null || assignments[repIdx] == colour) {
            assignments[repIdx] = colour
            true
        } else {
            false
        }
    }
}

val grammar = object : Grammar<List<Problem>>() {
    val colour by regexToken("[${uk.co.mjdk.aoc26.day02.Colour.entries.joinToString { it.char.toString() }}]").map { t ->
        val c = t.text.single()
        Colour.entries.first { t -> t.char == c }.let { Optional.of(it) }
    }
    val blank by literalToken("?").map(Optional.empty<Colour>())
    val space by colour or blank
    val nl by literalToken("\n")
    val problem = (oneOrMore(space) and -optional(nl)).map {
        Problem(it.size, it.mapIndexedNotNull { index, specified -> specified.getOrNull()?.let { c -> Problem.Entry(index, c) } })
    }
    override val root: Parser<List<Problem>> = oneOrMore(problem)
}

fun minPeriod(problem: Problem): Int =
    (1..problem.length).first { period ->
        val verifier = BarcodeVerifier(problem.length, period)
        problem.entries.all { entry -> verifier.tryAssign(entry.index, entry.colour) }
    }

fun main() = aoc(2026, 4, grammar) {
    part1 { barcodes ->
        barcodes.sumOf { problem ->
            minPeriod(problem)
        }
    }

    part2 { barcodes ->
        // could reparse, but ugh!
        val barcode = run {
            var offset = 0
            val entries = mutableListOf<Problem.Entry>()
            barcodes.forEach { problem ->
                problem.entries.forEach { entry ->
                    entries.add(entry.copy(index = entry.index + offset))
                }
                offset += problem.length
            }
            Problem(offset, entries)
        }

        minPeriod(barcode)
    }
}
