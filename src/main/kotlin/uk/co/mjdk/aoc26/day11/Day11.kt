package uk.co.mjdk.aoc26.day11

import me.alllex.parsus.parser.*
import me.alllex.parsus.token.literalToken
import me.alllex.parsus.token.regexToken
import uk.co.mjdk.aoc.aoc

sealed interface Op {
    operator fun invoke(acc: Long): Long
    fun inverse(result: Long): Long
    fun inverse(results: LongRange): LongRange

    data class Plus(val op: Long) : Op {
        override fun invoke(acc: Long): Long = acc + op
        override fun inverse(result: Long): Long = result - op
        override fun inverse(results: LongRange): LongRange = LongRange(inverse(results.first), inverse(results.last))
    }

    data class Minus(val op: Long) : Op {
        override fun invoke(acc: Long): Long = op - acc
        override fun inverse(result: Long): Long = invoke(result)
        override fun inverse(results: LongRange): LongRange = LongRange(inverse(results.last), inverse(results.first))
    }
}

sealed interface Cond {
    operator fun invoke(acc: Long): Boolean
    fun split(range: LongRange): SplitRange
    data class Lt(val op: Long) : Cond {
        override fun invoke(acc: Long): Boolean = acc < op
        override fun split(range: LongRange): SplitRange =
            SplitRange(range.first..<minOf(op, range.lastExclusive), maxOf(op, range.first)..range.last)
    }

    data class Gt(val op: Long) : Cond {
        override fun invoke(acc: Long): Boolean = acc > op
        override fun split(range: LongRange): SplitRange =
            SplitRange(maxOf(op + 1, range.first)..range.last, range.first..minOf(op, range.last))
    }

    data class SplitRange(val matchesCond: LongRange, val doesNotMatchCond: LongRange)
}

data class Inst(val op: Op, val cond: Cond?) {
    operator fun invoke(acc: Long): Long = if (cond != null && !cond(acc)) acc else op(acc)
    fun preImage(results: LongRange): Sequence<LongRange> = sequence {
        val inv = op.inverse(results)
        if (cond == null) {
            yield(inv)
        } else {
            // if the result does not match the condition, it is passed through unchanged by this instruction,
            // so forms part of the preimage as-is; if the inverse of the op _does_ match the condition, it is also part of the preimage

            // each of the results and inv is potentially partitioned by the cond
            // which are valid depends on the cond direction
            val resSplit = cond.split(results)
            val invSplit = cond.split(inv)

            resSplit.doesNotMatchCond.takeUnless { it.isEmpty() }?.let { yield(it) }
            invSplit.matchesCond.takeUnless { it.isEmpty() }?.let { yield(it) }
        }
    }
}

val grammar = object : Grammar<List<Inst>>() {
    val num by regexToken("-?[0-9]+").map { it.text.toLong() }
    val prefix by literalToken("acc = ")
    val plus by literalToken("acc + ")
    val minus by literalToken(" - acc")
    val condP by literalToken(" if acc ")
    val gt by literalToken("> ")
    val lt by literalToken("< ")
    val condGt by (-gt and num).map { Cond.Gt(it) }
    val condLt by (-lt and num).map { Cond.Lt(it) }
    val cond by (-condP and (condGt or condLt))
    val opPlus by (-prefix and -plus and num).map { Op.Plus(it) }
    val opMinus by (-prefix and num and -minus).map { Op.Minus(it) }
    val op by opPlus or opMinus
    val inst by (op and optional(cond)).map { (op, cond) -> Inst(op, cond) }
    val nl by literalToken("\n")
    override val root: Parser<List<Inst>> by separated(inst, nl)
}

val LongRange.lastExclusive: Long get() = last + 1
val LongRange.size get() = (last - first + 1).coerceAtLeast(0)

fun main() = aoc(2026, 11, grammar) {
    part1 { instructions ->
        instructions.fold(2026L) { acc, op -> op(acc) }
    }

    example(
        """
        acc = acc + 48 if acc < 460
        acc = 1538 - acc
        acc = 2109 - acc if acc > 1055
        acc = acc + 513
        acc = acc + -8 if acc > 1554
        acc = 3937 - acc
        acc = 4773 - acc if acc > 2385
        acc = acc + 1 if acc > 2380
        acc = 4765 - acc if acc < 2382
        acc = acc + -1 if acc < 2384
        acc = 4769 - acc if acc < 2385
        acc = acc + -359
    """.trimIndent()
    )

    part2 { instructions ->
        val current = mutableListOf(2026L..2026L)
        val buf = mutableListOf<LongRange>()
        instructions.asReversed().forEachIndexed { i, inst ->
            buf.addAll(current)
            current.clear()
            buf.forEach { acc ->
                current.addAll(inst.preImage(acc))
            }
//            println("[${i + 1}/${instructions.size}] $inst: ${buf.size} -> ${current.size}")

            // consolidate
            // there's probably a better way to embed this into a structure but meh
            buf.clear()
            if (current.size > 1) {
                current.sortBy { it.first }
                var curRange = current.first()
                for (range in current.asSequence().drop(1)) {
                    if (range.isEmpty()) continue
                    if (range.first <= curRange.last + 1) {
                        curRange = curRange.first..range.last
                    } else {
                        buf.add(curRange)
                        curRange = range
                    }
                }
                buf.add(curRange)
                current.clear()
                current.addAll(buf)
                buf.clear()
//                println("\tConsolidated to ${current.size}")
            }
        }
        current.sumOf { it.size }
    }
}
