package uk.co.mjdk.aoc26.day08

import me.alllex.parsus.parser.*
import me.alllex.parsus.token.literalToken
import me.alllex.parsus.token.regexToken
import uk.co.mjdk.aoc.aoc

data class Problem(
    val seed: String,
    val passwordStart: Int,
    val passwordLength: Int,
)

val grammar = object : Grammar<Problem>() {
    val nl by literalToken("\n")
    val tSeed by literalToken("Seed: ")
    val tStart by literalToken("Password start: ")
    val tLength by literalToken("Password length: ")
    val number by regexToken("""[0-9]+""").map { it.text.toInt() }
    val seed by regexToken("""[a-z]+""").map { it.text }

    override val root: Parser<Problem> by parser {
        tSeed()
        val seed = seed()
        nl()
        tStart()
        val start = number()
        nl()
        tLength()
        val length = number()
        optional(nl)()
        Problem(seed, start, length)
    }
}

fun main() = aoc(2026, 8, grammar) {
    example(
        """
        Seed: abcde
        Password start: 60
        Password length: 8
    """.trimIndent()
    )
    
    part1 { problem ->
        val requiredLength = problem.passwordStart + problem.passwordLength
        val buf = StringBuilder(requiredLength)
        buf.append(problem.seed)

        var step = 1
        while (buf.length < requiredLength) {
            val range = (step - 1)..<(step * 2 - 1)
            range.reversed().forEach { buf.append(buf[it]) }
            step++
        }

        buf.subSequence((problem.passwordStart - 1)..<(problem.passwordStart + problem.passwordLength - 1))
    }
}
