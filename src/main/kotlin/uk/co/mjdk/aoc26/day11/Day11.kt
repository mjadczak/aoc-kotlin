package uk.co.mjdk.aoc26.day11

import me.alllex.parsus.parser.*
import me.alllex.parsus.token.literalToken
import me.alllex.parsus.token.regexToken
import uk.co.mjdk.aoc.aoc

sealed interface Op {
    operator fun invoke(acc: Long): Long
    data class Plus(val op: Long) : Op {
        override fun invoke(acc: Long): Long = acc + op
    }

    data class Minus(val op: Long) : Op {
        override fun invoke(acc: Long): Long = op - acc
    }
}

sealed interface Cond {
    operator fun invoke(acc: Long): Boolean
    data class Lt(val op: Long) : Cond {
        override fun invoke(acc: Long): Boolean = acc < op
    }

    data class Gt(val op: Long) : Cond {
        override fun invoke(acc: Long): Boolean = acc > op
    }
}

data class Inst(val op: Op, val cond: Cond?) {
    operator fun invoke(acc: Long): Long = if (cond != null && !cond(acc)) acc else op(acc)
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

fun main() = aoc(2026, 11, grammar) {
    part1 { instructions ->
        instructions.fold(2026L) { acc, op -> op(acc) }
    }
}
