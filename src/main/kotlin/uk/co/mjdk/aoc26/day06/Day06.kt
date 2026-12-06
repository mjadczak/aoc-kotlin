package uk.co.mjdk.aoc26.day06

import me.alllex.parsus.parser.Grammar
import me.alllex.parsus.parser.*
import me.alllex.parsus.token.regexToken
import me.alllex.parsus.token.literalToken
import uk.co.mjdk.aoc.aoc
import java.util.SortedSet

@JvmInline
value class Light(val id: Int) : Comparable<Light> {
    override fun compareTo(other: Light): Int = id.compareTo(other.id)
}

data class InputEntry(val from: Light, val to: List<Light>)

class Graph private constructor(connections: List<Pair<Light, Light>>) {
    // this is wasteful, but for such small input it doesn't matter
    private val nodeMap: Map<Light, SortedSet<Light>> = buildMap {
        connections.forEach { (from, to) ->
            getOrPut(from) { sortedSetOf() }.add(to)
            getOrPut(to) { sortedSetOf() }.add(from)
        }
    }

    val cornerNodes: Set<Light>
    val sideNodes: Set<Light>

    init {
        val corners = mutableSetOf<Light>()
        val sides = mutableSetOf<Light>()
        nodeMap.forEach { (node, connections) ->
            when (val s = connections.size) {
                4 -> {} // inside
                3 -> sides.add(node)
                2 -> corners.add(node)
                else -> error("unexpected number of connections $s for node $node")
            }
        }
        cornerNodes = corners
        sideNodes = sides

        require(cornerNodes.size == 4) { "expected 4 corners but got $cornerNodes" }
        require(sideNodes.size % 4 == 0) { "Expected side nodes divisible by 4 but got ${sideNodes.size}" }
    }

    val insideNodes by lazy {
        buildSet {
            addAll(nodes)
            removeAll(cornerNodes)
            removeAll(sideNodes)
        }
    }

    fun connected(a: Light, b: Light): Boolean = nodeMap.getOrElse(a) { error("invalid node $a") }.contains(b)
    fun connections(node: Light): SortedSet<Light> = nodeMap.getOrElse(node) { error("invalid node $node") }
    val nodes: Set<Light> get() = nodeMap.keys
    fun isOuterNode(node: Light): Boolean = node in cornerNodes || node in sideNodes

    fun innerShell(): Graph = Graph(nodeMap.entries.flatMap { (from, to) ->
        if (isOuterNode(from)) emptyList() else to.toList().filterNot { isOuterNode(it) }.map { from to it }
    })

    companion object {
        operator fun invoke(entries: List<InputEntry>): Graph {
            val connections = entries.flatMap { entry ->
                entry.to.map { entry.from to it }
            }
            return Graph(connections)
        }
    }
}

val grammar = object : Grammar<List<InputEntry>>() {
    val light by regexToken("\\d+").map { Light(it.text.toInt()) }
    val nl by literalToken("\n")
    val dash by literalToken("-")
    val comma by literalToken(",")

    val contents by separated(light, comma, allowEmpty = false)
    val entry by (light and -dash and contents).map { (from, to) -> InputEntry(from, to) }
    override val root: Parser<List<InputEntry>> by separated(entry, nl, allowEmpty = false)
}

fun main() = aoc(2026, 6, grammar) {
    part1 { entries ->
        // because of the connection-first representation, we cannot have a 1-square graph!
        // so just be lazy and stop one step before that
        val secondLast = generateSequence(Graph(entries)) { it.innerShell() }.first { it.nodes.size == 9 }
        secondLast.insideNodes.also { check(it.size == 1) }.first()
    }
}
