package ph.para.shared.domain

import ph.para.shared.model.LngLat
import ph.para.shared.model.TileAddress
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sinh

/*
 * A flat patch in metres around one point: x east, y north. Over the few hundred metres of a walk
 * it is off by far less than a tile's own rounding, which is about 0.6 m at zoom 14.
 */

private const val WHOLE_TURN_DEG = 360.0
private const val HALF_TURN_DEG = 180.0

/** A point on the patch, in metres. */
internal data class PlanePoint(
    val x: Double,
    val y: Double,
) {
    fun metresTo(other: PlanePoint): Double = hypot(other.x - x, other.y - y)

    /** The point `part` of the way from here to `other`. */
    fun towards(
        other: PlanePoint,
        part: Double,
    ): PlanePoint = PlanePoint(x + (other.x - x) * part, y + (other.y - y) * part)
}

/** A box on the patch, in metres. */
internal class PlaneBox(
    val west: Double,
    val south: Double,
    val east: Double,
    val north: Double,
)

/** The patch around `origin`. */
internal class Plane(
    private val origin: LngLat,
) {
    private val xScale = M_PER_DEG * cos(toRadians(origin.lat))

    fun toPlane(point: LngLat): PlanePoint =
        PlanePoint((point.lng - origin.lng) * xScale, (point.lat - origin.lat) * M_PER_DEG)

    fun toLngLat(point: PlanePoint): LngLat =
        LngLat(origin.lng + point.x / xScale, origin.lat + point.y / M_PER_DEG)

    /** A tile's own square on the patch, without the edge it repeats of its neighbours. */
    fun boxOf(tile: TileAddress): PlaneBox {
        val southWest = toPlane(LngLat(tileLng(tile.x, tile.z), tileLat(tile.y + 1, tile.z)))
        val northEast = toPlane(LngLat(tileLng(tile.x + 1, tile.z), tileLat(tile.y, tile.z)))
        return PlaneBox(southWest.x, southWest.y, northEast.x, northEast.y)
    }
}

private fun tileLng(
    x: Int,
    z: Int,
): Double = x.toDouble() / (1 shl z) * WHOLE_TURN_DEG - HALF_TURN_DEG

private fun tileLat(
    y: Int,
    z: Int,
): Double = atan(sinh(PI - 2 * PI * y / (1 shl z))) * HALF_TURN_DEG / PI

/** A piece of a line inside a box, and which of its ends the box's edge made. */
internal class ClippedLine(
    val points: List<PlanePoint>,
    val isStartCut: Boolean,
    val isEndCut: Boolean,
)

/** Where a stretch enters and leaves a box, as parts of it. */
private class Inside(
    val enters: Double,
    val leaves: Double,
)

/** Where segment a-b is inside `box`, or null if it misses it (Liang-Barsky). */
private fun clipSegment(
    a: PlanePoint,
    b: PlanePoint,
    box: PlaneBox,
): Inside? {
    val east = b.x - a.x
    val north = b.y - a.y
    var enters = 0.0
    var leaves = 1.0

    /** @param outward how fast it goes out past an edge. @param room how far inside it starts. */
    fun clip(
        outward: Double,
        room: Double,
    ) = when {
        outward < 0 -> enters = max(enters, room / outward)

        outward > 0 -> leaves = min(leaves, room / outward)

        // Alongside the edge: all of it is past it, or none.
        room < 0 -> leaves = -1.0

        else -> Unit
    }
    clip(-east, a.x - box.west)
    clip(east, box.east - a.x)
    clip(-north, a.y - box.south)
    clip(north, box.north - a.y)
    return if (enters > leaves) null else Inside(enters, leaves)
}

/** The pieces of a line inside `box`. */
internal fun clipLine(
    line: List<PlanePoint>,
    box: PlaneBox,
): List<ClippedLine> {
    val pieces = mutableListOf<ClippedLine>()
    var points = mutableListOf<PlanePoint>()
    var isStartCut = false

    fun endPiece(isEndCut: Boolean) {
        if (points.size >= 2) pieces += ClippedLine(points, isStartCut, isEndCut)
        points = mutableListOf()
    }
    for (i in 1..line.lastIndex) {
        val (a, b) = line[i - 1] to line[i]
        val inside = clipSegment(a, b, box)
        if (inside == null) {
            endPiece(isEndCut = false)
            continue
        }
        if (points.isEmpty() || inside.enters > 0) {
            endPiece(isEndCut = false)
            points += a.towards(b, inside.enters)
            isStartCut = inside.enters > 0
        }
        points += a.towards(b, inside.leaves)
        if (inside.leaves < 1) endPiece(isEndCut = true)
    }
    endPiece(isEndCut = false)
    return pieces
}
