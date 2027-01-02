package ph.para.shared.domain

import ph.para.shared.model.LngLat
import ph.para.shared.model.WalkWay
import kotlin.math.max
import kotlin.math.min

/*
 * The walk from a commuter to where they board, along the streets of the basemap's own tiles, as the
 * website finds it (street-walk.ts). It is worked out on the phone with no outside service, so it
 * works offline too, and nobody is told where they are.
 */

/** How far round the two ends the streets are read, in metres: room for a walk round a block. */
internal const val STREETS_AROUND_M = 200.0

/** A walk longer than this many straight lines is more likely a gap in the map. */
private const val MOST_DETOUR = 3

/** Why a walk is the straight line. */
public enum class StraightReason { NoStreets, FarFromStreets, NoPath, Detour }

/**
 * @property line from the start to where it ends.
 * @property straightBecause null when the walk follows the streets.
 */
public class StreetWalk(
    public val line: List<LngLat>,
    public val metres: Double,
    public val straightBecause: StraightReason?,
) {
    /** Without the line, which starts where the commuter stands, so that no log carries it. */
    override fun toString(): String = "StreetWalk(straightBecause=$straightBecause)"
}

/**
 * The walk from `start` to `end` along `ways`, the basemap's ways round the two, or the straight
 * line where they give none. It goes through a few thousand of them, so call it off the main thread.
 */
public fun streetWalk(
    start: LngLat,
    end: LngLat,
    ways: List<WalkWay>,
): StreetWalk {
    fun straight(because: StraightReason) =
        StreetWalk(listOf(start, end), haversine(start, end), because)

    val plane = Plane(start)
    val from = plane.toPlane(start)
    val to = plane.toPlane(end)
    val graph = walkGraph(ways, plane, boxAround(from, to))
    if (graph.edges.isEmpty()) return straight(StraightReason.NoStreets)
    return when (val path = walkPath(graph, from, to)) {
        WalkPath.FarFromStreets -> {
            straight(StraightReason.FarFromStreets)
        }

        WalkPath.NoPath -> {
            straight(StraightReason.NoPath)
        }

        is WalkPath.Along -> {
            if (path.metres > MOST_DETOUR * from.metresTo(to) + STREETS_AROUND_M / 2) {
                straight(StraightReason.Detour)
            } else {
                StreetWalk(lineOf(path, plane, start, end), path.metres, straightBecause = null)
            }
        }
    }
}

/** The point half way along a walk, where its time stands. A walk has two points or more. */
public fun middleOf(line: List<LngLat>): LngLat =
    Track(line).let { it.pointAt(it.lengthM / 2).point }

private fun boxAround(
    from: PlanePoint,
    to: PlanePoint,
): PlaneBox =
    PlaneBox(
        west = min(from.x, to.x) - STREETS_AROUND_M,
        south = min(from.y, to.y) - STREETS_AROUND_M,
        east = max(from.x, to.x) + STREETS_AROUND_M,
        north = max(from.y, to.y) + STREETS_AROUND_M,
    )

/** The path on the ground, from the very start to the very end, each point once. */
private fun lineOf(
    path: WalkPath.Along,
    plane: Plane,
    start: LngLat,
    end: LngLat,
): List<LngLat> {
    val points = path.points.filterIndexed { k, at -> k == 0 || at != path.points[k - 1] }
    return listOf(start) + points.drop(1).dropLast(1).map(plane::toLngLat) + end
}
