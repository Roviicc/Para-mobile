package ph.para.shared.domain

import kotlin.math.abs

/*
 * The cheapest walk on the graph from one point to another (A*, guided by the straight distance), as
 * the website finds it (walk-path.ts). Neither point is on a street, so each is joined to the streets
 * near it at street level by a short straight step. That costs more than a street's metre, so the
 * walk takes the street and doesn't cut through a block.
 */

/** The farthest a walk's end may be from every street and still be joined to one, in metres. */
private const val REACH_M = 150

/** Streets this much farther than the nearest are tried too: the nearest may be a dead-end alley. */
private const val SLACK_M = 30
private const val MOST_APPROACHES = 8

/** What a metre off the streets costs, to a street's 1. Inside a block the way is not known. */
private const val OFF_STREET_FACTOR = 1.5

internal sealed interface WalkPath {
    class Along(
        val points: List<PlanePoint>,
        val metres: Double,
    ) : WalkPath

    /** An end is too far from every street. */
    data object FarFromStreets : WalkPath

    /** No streets join the two ends. */
    data object NoPath : WalkPath
}

/** Where an end of the walk may step onto a street. */
private class Approach(
    val edge: WalkEdge,
    val part: Double,
    val at: PlanePoint,
    val offM: Double,
)

/** The streets near `p`, the nearest first. */
private fun approachesTo(
    graph: WalkGraph,
    p: PlanePoint,
): List<Approach> {
    val near =
        graph.edges
            .filter { it.level.isGround }
            .map { edge ->
                val (a, b) = graph.nodes[edge.from] to graph.nodes[edge.to]
                val nearest = nearestOn(a, b, p)
                Approach(edge, nearest.part, a.towards(b, nearest.part), nearest.awayM)
            }.filter { it.offM <= REACH_M }
            .sortedBy { it.offM }
    val nearestM = near.firstOrNull()?.offM ?: 0.0
    return near.filter { it.offM <= nearestM + SLACK_M }.take(MOST_APPROACHES)
}

internal fun walkPath(
    graph: WalkGraph,
    start: PlanePoint,
    goal: PlanePoint,
): WalkPath {
    val fromStart = approachesTo(graph, start)
    val toGoal = approachesTo(graph, goal)
    if (fromStart.isEmpty() || toGoal.isEmpty()) return WalkPath.FarFromStreets
    val search = WalkSearch(graph, start, goal)
    fromStart.forEach { search.join(search.start, it) }
    toGoal.forEach { search.join(search.goal, it) }
    return search.run()
}

/** One search: the graph's nodes, the walk's two ends, and the steps from those onto the streets. */
private class WalkSearch(
    private val graph: WalkGraph,
    from: PlanePoint,
    to: PlanePoint,
) {
    private class Link(
        val to: Int,
        val metres: Double,
        val cost: Double,
    )

    /** Where a step meets a street. */
    private class Landing(
        val node: Int,
        val part: Double,
    )

    private class Step(
        val from: Int,
        val metres: Double,
    )

    val start: Int = graph.nodes.size
    val goal: Int = start + 1
    private val at = (graph.nodes + listOf(from, to)).toMutableList()
    private val joined = mutableMapOf<Int, MutableList<Link>>()
    private val landings = mutableMapOf<WalkEdge, MutableList<Landing>>()

    private fun link(
        from: Int,
        to: Int,
        metres: Double,
        cost: Double,
    ) {
        joined.getOrPut(from) { mutableListOf() } += Link(to, metres, cost)
        joined.getOrPut(to) { mutableListOf() } += Link(from, metres, cost)
    }

    /** Joins an end of the walk to a street, and there to the street's two ends. */
    fun join(
        end: Int,
        approach: Approach,
    ) {
        at += approach.at
        val node = at.lastIndex
        val edge = approach.edge

        fun along(
            to: Int,
            share: Double,
        ) = link(node, to, share * edge.metres, share * edge.cost)
        along(edge.from, approach.part)
        along(edge.to, 1 - approach.part)
        link(end, node, approach.offM, approach.offM * OFF_STREET_FACTOR)
        val others = landings.getOrPut(edge) { mutableListOf() }
        others.forEach { along(it.node, abs(it.part - approach.part)) }
        others += Landing(node, approach.part)
    }

    private fun linksOf(node: Int): List<Link> {
        val streets =
            graph.edgesAt.getOrNull(node).orEmpty().map { edge ->
                Link(if (edge.from == node) edge.to else edge.from, edge.metres, edge.cost)
            }
        return streets + joined[node].orEmpty()
    }

    fun run(): WalkPath {
        val costTo = mutableMapOf(start to 0.0)
        val cameBy = mutableMapOf<Int, Step>()
        val open = WalkQueue()
        open.push(at[start].metresTo(at[goal]), start)
        while (!open.isEmpty) {
            val node = open.pop()
            if (node == goal) return trace(cameBy)
            val here = costTo.getValue(node)
            for (next in linksOf(node)) {
                val through = here + next.cost
                if (through < (costTo[next.to] ?: Double.POSITIVE_INFINITY)) {
                    costTo[next.to] = through
                    cameBy[next.to] = Step(node, next.metres)
                    open.push(through + at[next.to].metresTo(at[goal]), next.to)
                }
            }
        }
        return WalkPath.NoPath
    }

    private fun trace(cameBy: Map<Int, Step>): WalkPath {
        val steps = generateSequence(cameBy[goal]) { cameBy[it.from] }.toList()
        return WalkPath.Along(
            points = steps.reversed().map { at[it.from] } + at[goal],
            metres = steps.sumOf { it.metres },
        )
    }
}

/** Nodes by what they cost, the cheapest first. One pushed again is simply met again, later. */
private class WalkQueue {
    private class Item(
        val cost: Double,
        val node: Int,
    )

    private val items = mutableListOf<Item>()

    val isEmpty: Boolean
        get() = items.isEmpty()

    fun push(
        cost: Double,
        node: Int,
    ) {
        items += Item(cost, node)
        var at = items.lastIndex
        while (at > 0) {
            val parent = (at - 1) / 2
            if (items[parent].cost <= items[at].cost) break
            swap(at, parent)
            at = parent
        }
    }

    fun pop(): Int {
        val cheapest = items.first()
        val last = items.removeAt(items.lastIndex)
        if (items.isNotEmpty()) {
            items[0] = last
            sink()
        }
        return cheapest.node
    }

    private fun sink() {
        var at = 0
        while (true) {
            val children = 2 * at + 1..minOf(2 * at + 2, items.lastIndex)
            val least = children.minByOrNull { items[it].cost } ?: return
            if (items[least].cost >= items[at].cost) return
            swap(at, least)
            at = least
        }
    }

    private fun swap(
        a: Int,
        b: Int,
    ) {
        items[a] = items[b].also { items[b] = items[a] }
    }
}
