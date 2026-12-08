package uk.co.mjdk.aoc26.day08

import me.alllex.parsus.parser.*
import me.alllex.parsus.token.literalToken
import me.alllex.parsus.token.regexToken
import uk.co.mjdk.aoc.aoc
import kotlin.math.sqrt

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

/**
 * Represents an absolute 0-based offset into the expanded string, starting at the first index _after_ the initial seed value.
 * The seed length can be added to obtain an offset into the full expanded string.
 */
@JvmInline
value class AbsCoord(val absIndex: Long) {
    fun toIter(): IterCoord {
        require(absIndex >= 0) { "$absIndex < 0" }
        // apply quadratic formula to i^2 - i - 2a = 0 and take the floor
        val iteration = ((1 + sqrt(1 + 8.0 * absIndex)) / 2).toLong()
        val start = iteration * (iteration - 1) / 2L
        return IterCoord(iteration, absIndex - start)
    }

    val referencesSeed: Boolean get() = absIndex < 0
}

/**
 * Represents an offset by the 1-based index of its iteration (seed value = 0th iteration) and the 0-based index of the character appended by that iteration.
 * Essentially a variable-base numbering system with two places only.
 */
data class IterCoord(val iteration: Long, val index: Long) {
    init {
        require(iteration > 0) { "Iteration must be positive" }
        require(index in 0L..<iteration) { "Iteration $iteration cannot contain index $index" }
    }

    fun next(): IterCoord = if (index == iteration - 1) {
        IterCoord(iteration + 1, 0)
    } else {
        IterCoord(iteration, index + 1)
    }

    fun prev(): IterCoord = if (index == 0L) {
        IterCoord(iteration - 1, iteration - 2)
    } else {
        IterCoord(iteration, index - 1)
    }

    fun toAbs(): AbsCoord {
        // sum(1..iter) + index
        return AbsCoord(iteration * (iteration - 1) / 2L + index)
    }

    // For any iter coord, the character it contains is copied from 2i - j - 2
    fun source(seedLength: Int): AbsCoord = AbsCoord(2 * iteration - index - 2 - seedLength)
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

    part2 { problem ->
        val seedLength = problem.seed.length
        val passRange = run {
            val start = 100_000_000_000_000L + problem.passwordStart.toLong() - 1
            val endExcl = start + problem.passwordLength.toLong()
            start..<endExcl
        }
        passRange.map { AbsCoord(it - seedLength.toLong()) }.map { targetCoord ->
            var curCoord = targetCoord
            while (!curCoord.referencesSeed) {
                curCoord = curCoord.toIter().source(seedLength)
            }
            problem.seed[curCoord.absIndex.toInt() + seedLength]
        }.joinToString(separator = "")
    }
}
