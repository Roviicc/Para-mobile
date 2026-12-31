package ph.para.shared.domain

import ph.para.shared.model.LngLat
import kotlin.math.cos

/** The box around some points, in degrees. The cheap question before any distance is measured. */
internal data class Bounds(
    val west: Double,
    val south: Double,
    val east: Double,
    val north: Double,
) {
    fun overlaps(other: Bounds): Boolean =
        west <= other.east &&
            other.west <= east &&
            south <= other.north &&
            other.south <= north

    operator fun contains(point: LngLat): Boolean =
        point.lng in west..east && point.lat in south..north

    /** This box, `metres` wider on every side. */
    fun paddedBy(metres: Double): Bounds {
        val lat = metres / M_PER_DEG
        val lng = lat / cos(toRadians((south + north) / 2))
        return Bounds(west - lng, south - lat, east + lng, north + lat)
    }
}

/** The box around these points. Around none, one that overlaps nothing. */
internal fun boundsOf(points: List<LngLat>): Bounds {
    var west = Double.POSITIVE_INFINITY
    var south = Double.POSITIVE_INFINITY
    var east = Double.NEGATIVE_INFINITY
    var north = Double.NEGATIVE_INFINITY
    for (point in points) {
        west = minOf(west, point.lng)
        south = minOf(south, point.lat)
        east = maxOf(east, point.lng)
        north = maxOf(north, point.lat)
    }
    return Bounds(west, south, east, north)
}
