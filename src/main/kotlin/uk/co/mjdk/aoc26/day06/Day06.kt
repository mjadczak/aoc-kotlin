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

data class Coord(val v: Int, val h: Int) {
    operator fun plus(other: Coord): Coord = Coord(v + other.v, h + other.h)
    operator fun minus(other: Coord): Coord = Coord(v - other.v, h - other.h)

    fun rotCw() = Coord(-h, v)
    fun rotCcw() = Coord(h, -v)
    fun flipV() = Coord(-v, h)
    fun flipH() = Coord(v, -h)
}

sealed interface CoordOp {
    fun apply(coord: Coord): Coord
    fun reverse(coord: Coord): Coord

    data class Offset(val offset: Coord) : CoordOp {
        override fun apply(coord: Coord): Coord = coord + offset
        override fun reverse(coord: Coord): Coord = coord - offset
    }

    data object RotateCw : CoordOp {
        override fun apply(coord: Coord): Coord = coord.rotCw()
        override fun reverse(coord: Coord): Coord = coord.rotCcw()
    }

    data object FlipV : CoordOp {
        override fun apply(coord: Coord): Coord = coord.flipV()
        override fun reverse(coord: Coord): Coord = coord.flipV()
    }

    data object FlipH : CoordOp {
        override fun apply(coord: Coord): Coord = coord.flipH()
        override fun reverse(coord: Coord): Coord = coord.flipH()
    }
}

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
    fun connections(node: Light): Set<Light> = nodeMap.getOrElse(node) { error("invalid node $node") }
    fun commonNeighbours(a: Light, b: Light): Set<Light> = connections(a).intersect(connections(b))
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

interface CoordMapping {
    operator fun get(light: Light): Coord
    operator fun get(coord: Coord): Light
    val size: Int
}

class CoordMapper(private val graph: Graph) : CoordMapping {
    private val lightToCoord = mutableMapOf<Light, Coord>()
    private val coordToLight = mutableMapOf<Coord, Light>()

    override operator fun get(light: Light): Coord =
        lightToCoord.getValue(light)

    override operator fun get(coord: Coord): Light =
        coordToLight.getValue(coord)

    override val size: Int get() = coordToLight.size

    fun assign(light: Light, coord: Coord) {
        require(light !in lightToCoord) { "cannot assign $light to $coord because it's already assigned to ${lightToCoord[light]}" }
        require(coord !in coordToLight) { "cannot assign $coord to $light because it's already assigned to ${coordToLight[coord]}" }
        lightToCoord[light] = coord
        coordToLight[coord] = light
    }

    fun unmappedNeighbours(light: Light): Set<Light> = graph.connections(light) - lightToCoord.keys

    fun unmappedCommonNeighbours(a: Light, b: Light): Set<Light> = graph.commonNeighbours(a, b) - lightToCoord.keys

    fun assignUniqueNeighbour(from: Coord, target: Coord): Light =
        unmappedNeighbours(this[from]).single().also {
            assign(it, target)
        }

    fun assignUniqueCommonNeighbour(a: Coord, b: Coord, target: Coord): Light =
        unmappedCommonNeighbours(this[a], this[b]).single().also {
            assign(it, target)
        }
}

class TransformingMapping(private val underlying: CoordMapping, val ops: List<CoordOp>) : CoordMapping {
    override val size: Int get() = underlying.size
    override fun get(light: Light): Coord = ops.fold(underlying[light]) { c, op -> op.apply(c) }
    override operator fun get(coord: Coord): Light = underlying[ops.foldRight(coord) { op, c -> op.reverse(c) }]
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
        secondLast.insideNodes.single()
    }

    part2 { entries ->
        val graph = Graph(entries)
        val middle9 = generateSequence(graph) { it.innerShell() }.first { it.nodes.size == 9 }
        val middleNode = middle9.insideNodes.single()
        val mapper = CoordMapper(graph)

        // bootstrap initial directions arbitrarily
        run {
            mapper.assign(middleNode, Coord(0, 0))
            val sides = middle9.sideNodes.toMutableSet()
            val rightNode = sides.first() // arbitrary
            sides.remove(rightNode)
            mapper.assign(rightNode, Coord(0, 1))

            // the left node is the one whose only common neighbour with the right one is the middle
            val leftNode = sides.first { n -> middle9.commonNeighbours(rightNode, n) == setOf(middleNode) }
            sides.remove(leftNode)
            mapper.assign(leftNode, Coord(0, -1))

            // assign up/down to the other two arbitrarily
            check(sides.size == 2)
            val (upNode, downNode) = sides.toList()
            mapper.assign(upNode, Coord(1, 0))
            mapper.assign(downNode, Coord(-1, 0))

            // corners
            val upLeftNode = (middle9.commonNeighbours(leftNode, upNode) - middleNode).single()
            val upRightNode = (middle9.commonNeighbours(rightNode, upNode) - middleNode).single()
            val downLeftNode = (middle9.commonNeighbours(leftNode, downNode) - middleNode).single()
            val downRightNode = (middle9.commonNeighbours(rightNode, downNode) - middleNode).single()

            mapper.assign(upLeftNode, Coord(1, -1))
            mapper.assign(upRightNode, Coord(1, 1))
            mapper.assign(downLeftNode, Coord(-1, -1))
            mapper.assign(downRightNode, Coord(-1, 1))
        }

        var radius = 1
        val signs = listOf(-1, 1)

        while (mapper[Coord(radius, radius)] !in graph.cornerNodes) {
            val next = radius + 1

            // extend the non-corner portions of all four edges
            for (pos in (-radius + 1) until radius) {
                for (s in signs) {
                    mapper.assignUniqueNeighbour(
                        Coord(s * radius, pos),
                        Coord(s * next, pos)
                    )
                    mapper.assignUniqueNeighbour(
                        Coord(pos, s * radius),
                        Coord(pos, s * next)
                    )
                }
            }

            // fill in the area around each corner
            for (sv in signs) {
                for (sh in signs) {
                    val v = sv * radius
                    val h = sh * radius
                    val nv = sv * next
                    val nh = sh * next

                    val oldCorner = Coord(v, h)

                    val vertical = Coord(nv, h)
                    val horizontal = Coord(v, nh)

                    // the two outward neighbours of the old corner
                    mapper.assignUniqueCommonNeighbour(
                        oldCorner,
                        Coord(nv, h - sh),
                        vertical
                    )
                    mapper.assignUniqueCommonNeighbour(
                        oldCorner,
                        Coord(v - sv, nh),
                        horizontal
                    )

                    // the new corner
                    mapper.assignUniqueCommonNeighbour(
                        vertical,
                        horizontal,
                        Coord(nv, nh)
                    )
                }
            }

            radius = next
        }

        check(mapper.size == graph.nodes.size) { "Expected all nodes to be mapped but only ${mapper.size} of ${graph.nodes.size} were" }

        val anchor = Light(1) to Coord(47, 30)
        val desired = mapOf(
            Light(2) to Coord(29, 59),
            Light(3) to Coord(56, 35),
        )

        // this should be all the unique transformations
        val transformations = listOf(
            listOf(),
            listOf(CoordOp.RotateCw),
            listOf(CoordOp.RotateCw, CoordOp.RotateCw),
            listOf(CoordOp.RotateCw, CoordOp.RotateCw, CoordOp.RotateCw),
        ).let {
            it + it.map { rots -> listOf(CoordOp.FlipH) + rots }
        }

        val correctMapping = transformations.firstNotNullOf { transformation ->
            val preShift = TransformingMapping(mapper, transformation)
            val offset = anchor.second - preShift[anchor.first]
            val postShift = TransformingMapping(mapper, transformation + CoordOp.Offset(offset))
            if (desired.all { (key, pos) ->
                    postShift[key] == pos
                }) postShift else null
        }

        correctMapping[Light(2026)].let { "${it.v},${it.h}" }
    }
}
