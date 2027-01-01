package ph.para.app.map

import ph.para.shared.domain.haversine
import ph.para.shared.model.LngLat
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/*
 * Where the chevrons of a lit line are at a moment, as the website places them (chevrons.ts): so far
 * apart on the screen, and moving along the line from where it starts.
 */

/** So far apart on the screen, a few more of them far out and a few less up close. */
private const val APART_DP = 112.0
private const val MORE_FAR_OUT = 1.2
private const val FEWER_UP_CLOSE = 0.8
private const val FAR_OUT_BELOW_ZOOM = 14.0
private const val UP_CLOSE_FROM_ZOOM = 16.0
private const val DP_PER_SECOND = 28.0

/** Two lines this near one another and running the same way are on one road, and share its chevrons. */
private const val SAME_ROAD_M = 8.0
private const val SAME_WAY_DEGREES = 45.0

private const val EQUATOR_M = 40_075_016.686
private const val TILE_DP = 512.0
private const val METRES_PER_DEGREE = 111_194.93
private const val HALF_TURN = 180.0
private const val WHOLE_TURN = 360.0
private const val MS_PER_SECOND = 1000.0

/** What of the map the chevrons are placed on, in degrees, and how close it is. */
internal data class ChevronView(
    val west: Double,
    val south: Double,
    val east: Double,
    val north: Double,
    val zoom: Double,
) {
    /** A screen wider each way, so that a map that is moved finds them there. */
    fun widened(): ChevronView {
        val across = east - west
        val up = north - south
        return ChevronView(west - across, south - up, east + across, north + up, zoom)
    }

    fun holds(other: ChevronView): Boolean =
        zoom == other.zoom &&
            other.west >= west &&
            other.east <= east &&
            other.south >= south &&
            other.north <= north

    fun holds(point: LngLat): Boolean = point.lng in west..east && point.lat in south..north
}

/** @property degrees which way it points, clockwise from north. */
internal class PlacedChevron(
    val at: LngLat,
    val degrees: Double,
)

/** A lit line, measured once. */
internal class ChevronTrack(
    private val line: List<LngLat>,
    earlier: List<ChevronTrack>,
) {
    private val metresAt: List<Double> =
        line.zipWithNext().runningFold(0.0) { metres, (from, to) -> metres + haversine(from, to) }
    private val degrees: List<Double> = line.zipWithNext { from, to -> degreesFrom(from, to) }
    private val latitude: Double = line[line.size / 2].lat
    private val shrink: Double = cos(Math.toRadians(latitude))

    /** The stretches where a line before it has chevrons already. */
    private val isCovered: List<Boolean> =
        degrees.indices.map { at -> earlier.any { it.covers(middleOf(at), degrees[at]) } }

    private fun middleOf(at: Int) =
        LngLat((line[at].lng + line[at + 1].lng) / 2, (line[at].lat + line[at + 1].lat) / 2)

    private fun covers(
        point: LngLat,
        way: Double,
    ): Boolean =
        degrees.indices.any { at ->
            isBeside(point, line[at], line[at + 1], shrink) &&
                turnBetween(degrees[at], way) <= SAME_WAY_DEGREES
        }

    /**
     * The chevrons in sight.
     *
     * @param flowedMs how long they have moved. Null where they stand still, as a picture would.
     */
    fun chevronsIn(
        view: ChevronView,
        flowedMs: Double?,
    ): List<PlacedChevron> {
        val metresPerDp = metresPerDp(latitude, view.zoom)
        val apart = apartDp(view.zoom) * metresPerDp
        val first =
            if (flowedMs == null) {
                apart / 2
            } else {
                flowedMs / MS_PER_SECOND * DP_PER_SECOND * metresPerDp % apart
            }
        val placed = mutableListOf<PlacedChevron>()
        var metres = first
        var at = 0
        while (metres < metresAt.last()) {
            while (at < degrees.lastIndex && metresAt[at + 1] < metres) at++
            val point = pointAt(at, metres)
            if (!isCovered[at] && view.holds(point)) placed += PlacedChevron(point, degrees[at])
            metres += apart
        }
        return placed
    }

    private fun pointAt(
        at: Int,
        metres: Double,
    ): LngLat {
        val length = metresAt[at + 1] - metresAt[at]
        val share = if (length > 0) (metres - metresAt[at]) / length else 0.0
        val (from, to) = line[at] to line[at + 1]
        return LngLat(
            lng = from.lng + (to.lng - from.lng) * share,
            lat = from.lat + (to.lat - from.lat) * share,
        )
    }
}

/** Every line that can have chevrons, each leaving the roads before it alone. Work it out off the main thread. */
internal fun chevronTracks(lines: List<List<LngLat>>): List<ChevronTrack?> {
    val before = mutableListOf<ChevronTrack>()
    return lines.map { line ->
        if (line.size < 2) null else ChevronTrack(line, before.toList()).also(before::add)
    }
}

/** In steps, so that they don't race along the line as the map comes closer. */
internal fun apartDp(zoom: Double): Double =
    when {
        zoom < FAR_OUT_BELOW_ZOOM -> APART_DP / MORE_FAR_OUT
        zoom >= UP_CLOSE_FROM_ZOOM -> APART_DP / FEWER_UP_CLOSE
        else -> APART_DP
    }

private fun metresPerDp(
    latitude: Double,
    zoom: Double,
): Double = EQUATOR_M * cos(Math.toRadians(latitude)) / (TILE_DP * 2.0.pow(zoom))

/** Flat is near enough for the length of a street. */
private fun degreesFrom(
    from: LngLat,
    to: LngLat,
): Double {
    val east = (to.lng - from.lng) * cos(Math.toRadians(from.lat))
    return Math.toDegrees(atan2(east, to.lat - from.lat))
}

private fun turnBetween(
    a: Double,
    b: Double,
): Double = abs((a - b).mod(WHOLE_TURN).let { if (it > HALF_TURN) it - WHOLE_TURN else it })

private fun isBeside(
    point: LngLat,
    from: LngLat,
    to: LngLat,
    shrink: Double,
): Boolean {
    val reach = SAME_ROAD_M / METRES_PER_DEGREE / shrink
    val isFar =
        max(from.lng, to.lng) < point.lng - reach ||
            min(from.lng, to.lng) > point.lng + reach ||
            max(from.lat, to.lat) < point.lat - reach ||
            min(from.lat, to.lat) > point.lat + reach
    if (isFar) return false
    val east = (to.lng - from.lng) * shrink
    val north = to.lat - from.lat
    val toEast = (point.lng - from.lng) * shrink
    val toNorth = point.lat - from.lat
    val lengthSquared = east * east + north * north
    val along = if (lengthSquared == 0.0) 0.0 else (toEast * east + toNorth * north) / lengthSquared
    val share = along.coerceIn(0.0, 1.0)
    val apart = hypot(toEast - east * share, toNorth - north * share)
    return apart * METRES_PER_DEGREE <= SAME_ROAD_M
}
