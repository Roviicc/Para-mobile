package ph.para.shared.model

import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** A point on the ground, in degrees. The published files write it `[lng, lat]`. */
public data class LngLat(
    val lng: Double,
    val lat: Double,
)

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
