package ph.para.shared.domain

import ph.para.shared.model.WalkWay

/**
 * How near two points must be to be one junction, in metres. Points of different tiles, or of ways
 * that share a junction, rarely land on the same spot once rounded to the tiles' grid, whose step at
 * zoom 14 is about 0.6 m.
 */
private const val JOIN_M = 1.5

/** @property cost what walking it costs: its metres times its way's cost factor. */
internal class WalkEdge(
    val from: Int,
    val to: Int,
    val metres: Double,
    val cost: Double,
    val level: WalkLevel,
)

/**
 * The streets round a walk: a node where ways meet, and an edge for each piece of way between.
 *
 * @property edgesAt each node's edges, whichever way they run.
 */
internal class WalkGraph(
    val nodes: List<PlanePoint>,
    val edges: List<WalkEdge>,
) {
    val edgesAt: List<List<WalkEdge>> =
        List(nodes.size) { mutableListOf<WalkEdge>() }.also { at ->
            for (edge in edges) {
                at[edge.from] += edge
                at[edge.to] += edge
            }
        }
}

/** The graph of the walkable ways inside `box`. */
internal fun walkGraph(
    ways: List<WalkWay>,
    plane: Plane,
    box: PlaneBox,
): WalkGraph {
    val network = noded(walkNetwork(ways, plane, box), JOIN_M)
    val junctions = junctionsOf(network.points)
    val nodeOf = mutableMapOf<Int, Int>()
    val nodes = mutableListOf<PlanePoint>()

    fun node(point: Int): Int =
        nodeOf.getOrPut(junctions[point]) {
            nodes += network.points[junctions[point]].at
            nodes.lastIndex
        }
    val edges =
        network.segments.mapNotNull { segment ->
            val from = node(segment.a)
            val to = node(segment.b)
            val metres = nodes[from].metresTo(nodes[to])
            val cost = metres * segment.kind.costFactor
            if (from == to) null else WalkEdge(from, to, metres, cost, segment.kind.level)
        }
    return WalkGraph(nodes, edges)
}

/** The point that stands for each point's junction: those within [JOIN_M] that may meet share one. */
private fun junctionsOf(points: List<WalkPoint>): List<Int> {
    val parent = IntArray(points.size) { it }

    fun find(point: Int): Int {
        var at = point
        while (parent[at] != at) {
            parent[at] = parent[parent[at]]
            at = parent[at]
        }
        return at
    }
    val grid = mutableMapOf<GridCell, MutableList<Int>>()
    points.forEachIndexed { index, point ->
        val cell = cellOf(point.at, JOIN_M)
        for (other in grid.around(cell)) {
            if (point.meets(points[other])) parent[find(index)] = find(other)
        }
        grid.getOrPut(cell) { mutableListOf() } += index
    }
    return points.indices.map(::find)
}

private fun WalkPoint.meets(other: WalkPoint): Boolean =
    at.metresTo(other.at) <= JOIN_M && (isFree || other.isFree || level == other.level)
