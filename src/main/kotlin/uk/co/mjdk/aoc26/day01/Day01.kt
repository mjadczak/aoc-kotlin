package uk.co.mjdk.aoc26.day01

import me.alllex.parsus.parser.Grammar
import me.alllex.parsus.parser.*
import me.alllex.parsus.token.literalToken
import me.alllex.parsus.token.regexToken
import uk.co.mjdk.aoc.aoc

val grammar = object : Grammar<List<Int>>() {
    val eol by literalToken("\n")

    val number by regexToken("\\d+").map { it.text.toInt() }
    val ids by parser {
        repeatZeroOrMore(parser {
            number().also {
                optional(eol)()
            }
        })
    }

    override val root by ids
}

fun main() = aoc(2026, 1, grammar) {
    part1 { ids ->
        ids.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(3).map { it.key }.reduce { a, b -> a*b }
    }

    part2 {
            ids ->
        ids.groupingBy { it }.eachCount().entries.sortedBy { it.value }.take(3).map { it.key }.reduce { a, b -> a*b }
    }
}
