package uk.co.mjdk.aoc26.day07

import me.alllex.parsus.parser.*
import me.alllex.parsus.token.literalToken
import me.alllex.parsus.token.regexToken
import uk.co.mjdk.aoc.aoc

data class Coord(val x: Int, val y: Int) {
    operator fun plus(other: Coord) = Coord(x + other.x, y + other.y)
    operator fun minus(other: Coord) = Coord(x - other.x, y - other.y)
    operator fun times(scalar: Int) = Coord(x * scalar, y * scalar)
    operator fun div(scalar: Int) = Coord(x / scalar, y / scalar)
}

@JvmInline
value class Anchor(val id: String)

sealed interface Locator {
    data class Absolute(val coord: Coord) : Locator
    data class Relative(val anchor: Anchor, val offset: Coord) : Locator
    data class Between(val anchor1: Anchor, val anchor2: Anchor) : Locator
}

class Navigator(val locators: Map<Anchor, Locator>) {
    private val resolved = mutableMapOf<Anchor, Coord>()

    fun locate(anchor: Anchor): Coord =
        resolved[anchor] ?: calculate(locators.getValue(anchor)).also { resolved[anchor] = it }

    private fun calculate(locator: Locator): Coord = when (locator) {
        is Locator.Absolute -> locator.coord
        is Locator.Relative -> locate(locator.anchor) + locator.offset
        is Locator.Between -> {
            val first = locate(locator.anchor1)
            val second = locate(locator.anchor2)
            val offset = second - first
            val halfwayOffset = offset / 2
            first + halfwayOffset
        }
    }
}

val grammar = object : Grammar<Map<Anchor, Locator>>() {
    val number by regexToken("""[+-]?\d+""").map { it.text.toInt() }
    val comma by literalToken(",")
    val coord by (number and -comma and number).map { (a, b) -> Coord(a, b) }
    val anchor by regexToken("""[A-Z]+""").map { Anchor(it.text) }
    val tIs by literalToken(" is ")
    val tIsAt by literalToken(" is at ")
    val tIsBetween by literalToken(" is between ")
    val tAnd by literalToken(" and ")
    val tFrom by literalToken(" from ")
    val nl by literalToken("\n")

    val abs by -tIsAt and coord.map { Locator.Absolute(it) }
    val rel by parser {
        tIs()
        val offset = coord()
        tFrom()
        val anchor = anchor()
        Locator.Relative(anchor, offset)
    }
    val between by parser {
        tIsBetween()
        val a1 = anchor()
        tAnd()
        val a2 = anchor()
        Locator.Between(a1, a2)
    }
    val locator by abs or rel or between

    val entry by anchor and locator
    override val root: Parser<Map<Anchor, Locator>> by separated(entry, nl).map { it.associate { it.toPair() } }
}

fun main() = aoc(2026, 7, grammar) {
    part1 { locations ->
        val nav = Navigator(locations)
        nav.locate(Anchor("SHOVEL")).let { "${it.x},${it.y}" }
    }
}
