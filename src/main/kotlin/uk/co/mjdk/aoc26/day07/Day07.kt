package uk.co.mjdk.aoc26.day07

import me.alllex.parsus.parser.*
import me.alllex.parsus.token.literalToken
import me.alllex.parsus.token.regexToken
import uk.co.mjdk.aoc.aoc
import kotlin.math.absoluteValue

data class Coord(val x: Int, val y: Int) {
    operator fun plus(other: Coord) = Coord(x + other.x, y + other.y)
    operator fun minus(other: Coord) = Coord(x - other.x, y - other.y)
    operator fun times(scalar: Int) = Coord(x * scalar, y * scalar)
    operator fun div(scalar: Int) = Coord(x / scalar, y / scalar)

    fun toRawString(): String = "$x,$y"

    companion object {
        val Zero = Coord(0, 0)
    }
}

@JvmInline
value class Anchor(val id: String) : Comparable<Anchor> {
    override fun compareTo(other: Anchor): Int = id.compareTo(other.id)
}

sealed interface Locator {
    data class Absolute(val coord: Coord) : Locator
    data class Relative(val anchor: Anchor, val offset: Coord) : Locator {
        init {
            require(offset != Coord.Zero)
        }
    }

    data class Between(val anchor1: Anchor, val anchor2: Anchor) : Locator {
        init {
            require(anchor1.id != anchor2.id)
        }
    }
}


fun gcd(a: Int, b: Int): Int = if (b == 0) a else gcd(b, a % b)

/**
 * Models a single equation of the form sum(c_i*a_i) = C
 */
@ConsistentCopyVisibility
data class Relation private constructor(val coefficients: Map<Anchor, Int>, val constant: Coord) {
    init {
        require(coefficients.isNotEmpty() || constant == Coord.Zero) { "Invalid relation" }
    }

    val determinesAnchor: Boolean get() = coefficients.size == 1
    fun determinesAnchor(anchor: Anchor): Boolean = determinesAnchor && anchor in coefficients
    val isIdentity: Boolean get() = coefficients.isEmpty()
    fun calculateAnchor(): Pair<Anchor, Coord> {
        require(determinesAnchor) { "Relation does not determine an anchor" }
        val entry = coefficients.entries.single()
        check(entry.value == 1)
        return entry.key to constant
    }

    // the combining of the maps is going to be quite inefficient, optimise if it's slow

    operator fun plus(other: Relation): Relation {
        val keys = coefficients.keys + other.coefficients.keys
        val coeff = keys.associateWith {
            (coefficients[it] ?: 0) + (other.coefficients[it] ?: 0)
        }
        val const = constant + other.constant
        return of(coeff, const)
    }

    operator fun minus(other: Relation): Relation {
        val keys = coefficients.keys + other.coefficients.keys
        val coeff = keys.associateWith {
            (coefficients[it] ?: 0) - (other.coefficients[it] ?: 0)
        }
        val const = constant - other.constant
        return of(coeff, const)
    }

    // private since non-canonical relations only allowed internally
    private operator fun times(scalar: Int): Relation =
        Relation(coefficients.mapValues { it.value * scalar }, constant * scalar)

    fun substituteInto(other: Relation, anchor: Anchor): Relation {
        val thisMul = coefficients[anchor] ?: error("$anchor not present in $this")
        val otherMul = other.coefficients[anchor] ?: error("$anchor not present in $other")
        val gcdMul = gcd(thisMul, otherMul)
        val thisScale = otherMul / gcdMul
        val otherScale = thisMul / gcdMul

        return (this * thisScale) - (other * otherScale)
    }

    override fun toString(): String = coefficients.entries.sortedBy { it.key }
        .joinToString(separator = " + ", postfix = " = ${constant.toRawString()}") { (k, v) -> "$v×${k.id}" }

    companion object {
        fun of(coefficients: Map<Anchor, Int>, constant: Coord): Relation {
            // enforce canonical form: GCD of all coefficients and both coord components is 1,
            // the first coefficient (alphabetically) is positive
            // all coefficients are non-zero


            val nonZero = coefficients.filterValues { it != 0 }

            if (nonZero.isEmpty()) {
                return Relation(emptyMap(), constant)
            }

            val gcd = nonZero.values.asSequence().plus(constant.x).plus(constant.y).filterNot { it == 0 }
                .map { it.absoluteValue }.reduce { a, b -> gcd(a, b) }
            val topCoeff = nonZero.entries.minBy { it.key }.value
            val div = if (topCoeff < 0) -gcd else gcd
            val coeff = buildMap {
                coefficients.forEach { (anchor, mult) ->
                    if (mult != 0) {
                        put(anchor, mult / div)
                    }
                }
            }
            return Relation(coeff, constant / div)
        }

        fun from(anchor: Anchor, locator: Locator): Relation = when (locator) {
            is Locator.Absolute -> of(mapOf(anchor to 1), locator.coord)
            is Locator.Relative -> of(mapOf(anchor to 1, locator.anchor to -1), locator.offset)
            is Locator.Between -> of(mapOf(anchor to 2, locator.anchor1 to -1, locator.anchor2 to -1), Coord.Zero)
        }
    }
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

class SubstitutingNavigator(locators: List<Pair<Anchor, Locator>>) {
    private val initialRelations = locators.map { (anchor, locator) -> Relation.from(anchor, locator) }.toSet()

    fun locate(target: Anchor): Coord {
        // wanted to use SortedSet to automatically prefer smaller relations first but we end up requiring the comparator to not compare equal for non-equal relations too, i.e. we'd be forced to assign a total order
        val pending = initialRelations.toMutableSet()
        val newRelations = mutableListOf<Relation>()
        while (pending.isNotEmpty()) {
            val pivot = pending.firstOrNull {
                if (!it.determinesAnchor) return@firstOrNull false

                // can't decide if this is ugly or clever
                if (target in it.coefficients) {
                    if (it.determinesAnchor(target)) {
                        return@locate it.calculateAnchor().second
                    } else {
                        false
                    }
                } else {
                    true
                }
            } ?: pending.first()

            pending.remove(pivot)

            // could try and keep track of which anchors are used where, but meh
            val pivotAnchor = pivot.coefficients.keys.first { it != target }

            // could make a nice helper for this mutable iteration, but meh

            with(pending.iterator()) {
                while (hasNext()) {
                    val relation = next()
                    if (pivotAnchor in relation.coefficients) {
                        remove()
                        val substituted = pivot.substituteInto(relation, pivotAnchor)
                        if (!substituted.isIdentity) newRelations.add(substituted)
                    }
                }
            }

            pending.addAll(newRelations)
            newRelations.clear()
        }

        error("Eliminated all relations without finding $target")
    }
}

val grammar = object : Grammar<List<Pair<Anchor, Locator>>>() {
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

    val entry by (anchor and locator).map { it.toPair() }
    override val root: Parser<List<Pair<Anchor, Locator>>> by separated(entry, nl)
}

fun main() = aoc(2026, 7, grammar) {
    part1 { locations ->
        val nav = Navigator(locations.toMap()) // clobbers dupes but good enough for part 1
        nav.locate(Anchor("SHOVEL")).toRawString()
    }

    part2 { locations ->
        val nav = SubstitutingNavigator(locations)
        nav.locate(Anchor("X")).toRawString()
    }
}
