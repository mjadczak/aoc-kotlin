package uk.co.mjdk.aoc26.day05

import kotlinx.collections.immutable.PersistentList
import me.alllex.parsus.parser.Grammar
import me.alllex.parsus.parser.*
import me.alllex.parsus.token.regexToken
import me.alllex.parsus.token.literalToken
import uk.co.mjdk.aoc.aoc

sealed interface Operation {
    fun apply(display: Long): Long

    data class Append(val digit: Long) : Operation {
        init {
            require(digit in 0..9)
        }

        override fun apply(display: Long): Long = display * 10 + digit
    }

    data class Multiply(val number: Long) : Operation {
        init {
            require(number >= 0)
        }

        override fun apply(display: Long): Long = display * number
    }

    data class Divide(val number: Long) : Operation {
        init {
            require(number >= 0)
        }

        override fun apply(display: Long): Long = display / number
    }

    data class Replace(val fromDigit: Long, val toDigit: Long) : Operation {
        init {
            require(fromDigit in 0..9)
            require(toDigit in 0..9)
        }

        override fun apply(display: Long): Long {
            // 0 is a special case since we still want to treat it as one digit
            if (fromDigit == display) {
                return toDigit
            }

            var result = 0L
            var num = display
            var power = 1L
            while (num > 0L) {
                val digit = (num % 10L).let { if (it == fromDigit) toDigit else it }
                result += power * digit
                num /= 10L
                power *= 10L
            }
            return result
        }
    }

    data object Oct : Operation {
        override fun apply(display: Long): Long {
            var result = 0L
            var num = display
            var power = 1L
            while (num > 0L) {
                val digit = num % 8L
                result += power * digit
                num /= 8L
                power *= 10L
            }
            return result
        }
    }

    data object Bksp : Operation {
        override fun apply(display: Long): Long = display / 10
    }
}

val grammar = object : Grammar<List<Operation>>() {
    val number by regexToken("\\d+").map { it.text.toLong() }
    val bracketL by literalToken("[")
    val bracketR by literalToken("]")
    val arrow by literalToken("->")
    val mul by literalToken("*")
    val div by literalToken("/")
    val oct by literalToken("oct")
    val bksp by literalToken("bksp")
    val sp by literalToken(" ")

    private val <T> Parser<T>.bracketed: Parser<T> get() = this.between(bracketL, bracketR)

    val opAppend by number.map { Operation.Append(it) }.bracketed
    val opMultiply by (-mul and number).map { Operation.Multiply(it) }.bracketed
    val opDivide by (-div and number).map { Operation.Divide(it) }.bracketed
    val opReplace by (number and -arrow and number).map { (from, to) -> Operation.Replace(from, to) }.bracketed
    val opOct by oct.map(Operation.Oct).bracketed
    val opBksp by bksp.map(Operation.Bksp).bracketed
    val operation by opAppend or opMultiply or opDivide or opReplace or opOct or opBksp

    override val root: Parser<List<Operation>> = oneOrMore((operation and -optional(sp)))
}

fun <T> List<T>.tuplesOfUpTo(length: Int): Sequence<Sequence<T>> =
    generateSequence(sequenceOf(emptySequence<T>())) { prev ->
        asSequence().flatMap { head ->
            prev.map { tail -> sequenceOf(head) + tail }
        }
    }
        .take(length + 1)
        .flatten()

val Long.isValid: Boolean
    get() = this < 10_000

fun main() = aoc(2026, 5, grammar) {
    example("[9] [*9] [/2] [1->9] [oct] [bksp]")

    part1 { operations ->
        val seen = mutableSetOf<Long>()
        operations.tuplesOfUpTo(3).forEach { operations ->
            val result = operations.fold(0L) { display, op -> op.apply(display) }
            seen += result
        }
        seen.sum()
    }

    part2 { operations ->
        val seen = mutableSetOf(0L)
        val frontier = mutableSetOf(0L)
        while (frontier.isNotEmpty()) {
            val thisRound = frontier.toList()
            frontier.clear()
            operations.forEach { op ->
                thisRound.forEach { start ->
                    val res = op.apply(start)
                    if (res.isValid && seen.add(res)) {
                        frontier.add(res)
                    }
                }
            }
        }
        seen.sum()
    }
}
