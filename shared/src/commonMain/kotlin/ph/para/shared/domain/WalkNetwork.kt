package ph.para.shared.domain

import ph.para.shared.model.WalkWay

/** A way's point on the patch. */
internal class WalkPoint(
    val at: PlanePoint,
    val level: WalkLevel,
    /** A way's own end, and not one a tile's edge or the search's box made. It may meet any level. */
    val isFree: Boolean,
)

/** A straight piece of a way, between two points of its network by their places in the list. */
internal data class WalkSegment(
    val a: Int,
    val b: Int,
    val kind: WalkKind,
)

internal class WalkNetwork(
    val points: List<WalkPoint>,
    val segments: List<WalkSegment>,
)

/** The walkable ways inside `box`, as one network of points and segments. */
internal fun walkNetwork(
    ways: List<WalkWay>,
    plane: Plane,
    box: PlaneBox,
): WalkNetwork {
    val points = mutableListOf<WalkPoint>()
    val segments = mutableListOf<WalkSegment>()
    for (way in ways) {
        val kind = walkKind(way.facts) ?: continue
        for (piece in piecesOf(way, plane, box)) {
            val first = points.size
            piece.points.forEachIndexed { k, at ->
                val isFree =
                    (k == 0 && !piece.isStartCut) ||
                        (k == piece.points.lastIndex && !piece.isEndCut)
                points += WalkPoint(at, kind.level, isFree)
                if (k > 0) segments += WalkSegment(first + k - 1, first + k, kind)
            }
        }
    }
    return WalkNetwork(points, segments)
}

/** A way's pieces inside both its own tile and the box, and which of their ends were cut. */
private fun piecesOf(
    way: WalkWay,
    plane: Plane,
    box: PlaneBox,
): List<ClippedLine> {
    val own = way.tile?.let(plane::boxOf)
    return way.lines
        .map { line -> line.map(plane::toPlane) }
        .flatMap { line ->
            if (own == null) {
                listOf(ClippedLine(line, isStartCut = false, isEndCut = false))
            } else {
                clipLine(line, own)
            }
        }.flatMap { inTile ->
            clipLine(inTile.points, box).map { piece ->
                // An end the tile's edge made is still that end, if the box left it there.
                val isStartCut =
                    inTile.isStartCut && piece.points.first() == inTile.points.first()
                val isEndCut = inTile.isEndCut && piece.points.last() == inTile.points.last()
                ClippedLine(
                    piece.points,
                    isStartCut = piece.isStartCut || isStartCut,
                    isEndCut = piece.isEndCut || isEndCut,
                )
            }
        }
}

/**
 * A network with a point wherever a free end meets a segment, or two ways cross, at one level.
 *
 * The tiles keep a junction as a shared point only where simplifying left it. A side street often
 * ends on the middle of a main street's straight segment, and two streets may cross with no point at
 * all where they meet. A point put there lets the walk turn. It is never put between levels: a
 * street that passes under a bridge doesn't meet it (the website's walk-noding.ts).
 */
internal fun noded(
    network: WalkNetwork,
    joinM: Double,
): WalkNetwork {
    val cuts = Cuts(network)
    val grid = segmentGrid(network.points.map { it.at }, network.segments)
    network.points.forEachIndexed { index, point ->
        if (point.isFree) {
            grid
                .around(cellOf(point.at, SEGMENT_CELL_M))
                .distinct()
                .filter { network.segments[it].let { way -> way.a != index && way.b != index } }
                .forEach { cuts.whereItEnds(point, it, joinM) }
        }
    }
    val tried = mutableSetOf<Pair<Int, Int>>()
    for (cell in grid.values) {
        cell.forEachIndexed { at, first ->
            for (second in cell.subList(at + 1, cell.size)) {
                // A cell holds its segments in their order, so a pair is always this way round.
                if (cuts.canCross(first, second) && tried.add(first to second)) {
                    cuts.whereTheyCross(first, second)
                }
            }
        }
    }
    return cuts.made()
}

/** The points put into a network's segments, and the segments cut at them. */
private class Cuts(
    private val network: WalkNetwork,
) {
    private class Cut(
        val part: Double,
        val point: Int,
    )

    private val points = network.points.toMutableList()
    private val cutsOf = mutableMapOf<Int, MutableList<Cut>>()

    private fun start(segment: Int) = points[network.segments[segment].a].at

    private fun end(segment: Int) = points[network.segments[segment].b].at

    private fun levelOf(segment: Int) = network.segments[segment].kind.level

    private fun put(
        at: PlanePoint,
        level: WalkLevel,
    ): Int {
        points += WalkPoint(at, level, isFree = false)
        return points.lastIndex
    }

    private fun cut(
        segment: Int,
        part: Double,
        point: Int,
    ) {
        cutsOf.getOrPut(segment) { mutableListOf() } += Cut(part, point)
    }

    fun whereItEnds(
        point: WalkPoint,
        segment: Int,
        joinM: Double,
    ) {
        val level = levelOf(segment)
        if (!level.isGround && level != point.level) return
        val (a, b) = start(segment) to end(segment)
        val nearest = nearestOn(a, b, point.at)
        val lengthM = a.metresTo(b)
        val isAtAnEnd =
            nearest.part * lengthM <= joinM || (1 - nearest.part) * lengthM <= joinM
        if (nearest.awayM > joinM || isAtAnEnd) return
        cut(segment, nearest.part, put(a.towards(b, nearest.part), level))
    }

    fun canCross(
        first: Int,
        second: Int,
    ): Boolean = levelOf(first).isGround && levelOf(first) == levelOf(second)

    fun whereTheyCross(
        first: Int,
        second: Int,
    ) {
        val (a, b) = start(first) to end(first)
        val crossing = crossingOf(a, b, start(second), end(second)) ?: return
        val point = put(a.towards(b, crossing.ofFirst), levelOf(first))
        cut(first, crossing.ofFirst, point)
        cut(second, crossing.ofSecond, point)
    }

    fun made(): WalkNetwork =
        WalkNetwork(
            points,
            network.segments.flatMapIndexed { index, segment ->
                val between = cutsOf[index].orEmpty().sortedBy { it.part }.map { it.point }
                (listOf(segment.a) + between + segment.b).zipWithNext { a, b ->
                    segment.copy(a = a, b = b)
                }
            },
        )
}
