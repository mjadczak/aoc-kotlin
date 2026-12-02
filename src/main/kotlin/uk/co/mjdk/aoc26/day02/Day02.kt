package uk.co.mjdk.aoc26.day02

import me.alllex.parsus.parser.Grammar
import me.alllex.parsus.parser.*
import me.alllex.parsus.token.regexToken
import uk.co.mjdk.aoc.aoc
import java.util.EnumMap

enum class Colour(val char: Char) {
    Red('r'),
    Orange('o'),
    Yellow('y'),
    Green('g'),
    Blue('b'),
    Violet('v');

    val bestSteps: Sequence<Colour> by lazy {
        entries.reversed().asSequence().let { it + it }.drop(entries.size - ordinal - 1).take(entries.size)
    }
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

    part2 { colours ->
        val remaining: EnumMap<Colour, Int> = EnumMap(colours.groupingBy { it }.eachCount())
        Colour.entries.forEach {c ->
            if (c !in remaining) remaining[c] = 0
        }
        var current = Colour.Red
        var total: Long = 0
        while (true) {
            val next = current.bestSteps.firstOrNull { c ->
                val rem = remaining.getValue(c)
                if (rem > 0) {
                    remaining[c] = rem - 1
                    true
                } else {
                    false
                }
            } ?: break
            total += current.stepsTo(next)
            current = next
        }
        total
    }
}
