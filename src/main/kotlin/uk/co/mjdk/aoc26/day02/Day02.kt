package uk.co.mjdk.aoc26.day02

import me.alllex.parsus.parser.Grammar
import me.alllex.parsus.parser.*
import me.alllex.parsus.token.regexToken
import uk.co.mjdk.aoc.aoc

enum class Colour(val char: Char) {
    Red('r'),
    Orange('o'),
    Yellow('y'),
    Green('g'),
    Blue('b'),
    Violet('v');
}

private fun (Long).remainder(other: Long): Long = (this % other + other) % other

fun Colour.stepsTo(other: Colour): Long =
    (other.ordinal - ordinal - 1).toLong().remainder(Colour.entries.size.toLong()) + 1L

val grammar = object : Grammar<List<Colour>>() {
    val colour by regexToken("[${Colour.entries.joinToString { it.char.toString() }}]").map { t ->
        val c = t.text.single()
        Colour.entries.first { t -> t.char == c }
    }
    override val root by repeated(colour, 1)
}

fun main() = aoc(2026, 2, grammar) {
    part1 { colours ->
        (sequenceOf(Colour.Red) + colours.asSequence()).zipWithNext().sumOf { (a, b) -> a.stepsTo(b) }
    }
}
