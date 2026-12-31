package ph.para.shared.domain

import ph.para.shared.model.LngLat
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

private const val EARTH_RADIUS_M = 6_371_000.0
private const val HALF_TURN_DEG = 180

internal fun toRadians(degrees: Double): Double = degrees * PI / HALF_TURN_DEG

/** Metres in a degree of latitude, on the sphere [haversine] measures on. */
internal val M_PER_DEG: Double = toRadians(1.0) * EARTH_RADIUS_M

/** Great-circle distance in metres. */
public fun haversine(
    a: LngLat,
    b: LngLat,
): Double {
    val sinLat = sin(toRadians(b.lat - a.lat) / 2)
    val sinLng = sin(toRadians(b.lng - a.lng) / 2)
    val h = sinLat * sinLat + cos(toRadians(a.lat)) * cos(toRadians(b.lat)) * sinLng * sinLng
    return 2 * EARTH_RADIUS_M * asin(sqrt(h))
}

/** The point `part` of the way from `a` to `b`. */
internal fun between(
    a: LngLat,
    b: LngLat,
    part: Double,
): LngLat = LngLat(a.lng + (b.lng - a.lng) * part, a.lat + (b.lat - a.lat) * part)

/** The point of segment a-b nearest `p`, on a flat patch around `a`. Fine at a street's scale. */
internal fun nearestOnSegment(
    p: LngLat,
    a: LngLat,
    b: LngLat,
): LngLat {
    val shrink = cos(toRadians(a.lat))
    val east = (b.lng - a.lng) * shrink
    val north = b.lat - a.lat
    val lengthSquared = east * east + north * north
    if (lengthSquared == 0.0) return a
    val along = (p.lng - a.lng) * shrink * east + (p.lat - a.lat) * north
    return between(a, b, (along / lengthSquared).coerceIn(0.0, 1.0))
}

/** Metres from `p` to segment a-b, on the same flat patch. */
internal fun pointToSegmentM(
    p: LngLat,
    a: LngLat,
    b: LngLat,
): Double {
    val nearest = nearestOnSegment(p, a, b)
    val east = (p.lng - nearest.lng) * cos(toRadians(a.lat))
    return hypot(east, p.lat - nearest.lat) * M_PER_DEG
}
