package ph.para.shared.domain

import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/*
 * Geometry of straight segments on the patch: a grid to find those near a point, the nearest point
 * of one, and where two cross (the website's walk-segment-grid.ts).
 */

internal data class GridCell(
    val x: Int,
    val y: Int,
)

/** The cell a point is in, of a grid this wide. */
internal fun cellOf(
    point: PlanePoint,
    cellM: Double,
): GridCell = GridCell(floor(point.x / cellM).toInt(), floor(point.y / cellM).toInt())

/** What is held in a cell and in the eight round it, column by column. */
internal fun <T> Map<GridCell, List<T>>.around(cell: GridCell): List<T> =
    (cell.x - 1..cell.x + 1).flatMap { x ->
        (cell.y - 1..cell.y + 1).flatMap { y -> this[GridCell(x, y)].orEmpty() }
    }

/** So wide that a street's segment is in few cells, and a cell holds few segments. */
internal const val SEGMENT_CELL_M = 20.0

/** The segments' places in their list, by the cells that the box round each touches. */
internal fun segmentGrid(
    points: List<PlanePoint>,
    segments: List<WalkSegment>,
): Map<GridCell, List<Int>> {
    val grid = mutableMapOf<GridCell, MutableList<Int>>()
    segments.forEachIndexed { index, segment ->
        val (a, b) = points[segment.a] to points[segment.b]
        val first = cellOf(PlanePoint(min(a.x, b.x), min(a.y, b.y)), SEGMENT_CELL_M)
        val last = cellOf(PlanePoint(max(a.x, b.x), max(a.y, b.y)), SEGMENT_CELL_M)
        for (x in first.x..last.x) {
            for (y in first.y..last.y) grid.getOrPut(GridCell(x, y)) { mutableListOf() } += index
        }
    }
    return grid
}

/** The point of a segment nearest some point: how far along it is, as a part, and how far off. */
internal class Nearest(
    val part: Double,
    val awayM: Double,
)

internal fun nearestOn(
    a: PlanePoint,
    b: PlanePoint,
    p: PlanePoint,
): Nearest {
    val east = b.x - a.x
    val north = b.y - a.y
    val lengthSquared = east * east + north * north
    val along = (p.x - a.x) * east + (p.y - a.y) * north
    val part = if (lengthSquared == 0.0) 0.0 else (along / lengthSquared).coerceIn(0.0, 1.0)
    return Nearest(part, a.towards(b, part).metresTo(p))
}

/** Where two segments cross, as a part of each. */
internal class Crossing(
    val ofFirst: Double,
    val ofSecond: Double,
)

/** Where a-b and c-d cross, strictly inside both. Null where they don't. */
internal fun crossingOf(
    a: PlanePoint,
    b: PlanePoint,
    c: PlanePoint,
    d: PlanePoint,
): Crossing? {
    val (rx, ry) = b.x - a.x to b.y - a.y
    val (sx, sy) = d.x - c.x to d.y - c.y
    val denominator = rx * sy - ry * sx
    if (denominator == 0.0) return null
    val ofFirst = ((c.x - a.x) * sy - (c.y - a.y) * sx) / denominator
    val ofSecond = ((c.x - a.x) * ry - (c.y - a.y) * rx) / denominator
    val isInsideBoth = ofFirst > 0 && ofFirst < 1 && ofSecond > 0 && ofSecond < 1
    return if (isInsideBoth) Crossing(ofFirst, ofSecond) else null
}
