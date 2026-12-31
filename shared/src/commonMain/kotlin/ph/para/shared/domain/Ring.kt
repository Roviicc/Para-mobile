package ph.para.shared.domain

import ph.para.shared.model.Hotspot
import ph.para.shared.model.LngLat
import kotlin.math.abs

/**
 * A polygon's corners in order, the last edge back to the first implied. A hotspot is a few hundred
 * metres across at most, so plain degrees do.
 */
internal typealias Ring = List<LngLat>

/** How near zero counts as zero, in square degrees. */
private const val EPSILON = 1e-12

private const val LEAST_CORNERS = 3

/** The corners of a hotspot's box. None when it has no box. */
internal fun hotspotRing(hotspot: Hotspot): Ring {
    val outer = hotspot.area?.firstOrNull().orEmpty()
    return if (outer.size > 1 && outer.first() == outer.last()) outer.dropLast(1) else outer
}

internal fun isRing(ring: Ring): Boolean = ring.size >= LEAST_CORNERS

/** Whether the point is in the polygon. One exactly on an edge is, as a road on a kerb is. */
private fun isInside(
    p: LngLat,
    ring: Ring,
): Boolean {
    var isInside = false
    var b = ring.last()
    for (a in ring) {
        if (isOnSegment(p, a, b)) return true
        val isAcross = (a.lat > p.lat) != (b.lat > p.lat)
        if (isAcross && p.lng < (b.lng - a.lng) * (p.lat - a.lat) / (b.lat - a.lat) + a.lng) {
            isInside = !isInside
        }
        b = a
    }
    return isInside
}

private fun isOnSegment(
    p: LngLat,
    a: LngLat,
    b: LngLat,
): Boolean {
    val cross = (b.lng - a.lng) * (p.lat - a.lat) - (b.lat - a.lat) * (p.lng - a.lng)
    return abs(cross) < EPSILON &&
        p.lng in minOf(a.lng, b.lng) - EPSILON..maxOf(a.lng, b.lng) + EPSILON &&
        p.lat in minOf(a.lat, b.lat) - EPSILON..maxOf(a.lat, b.lat) + EPSILON
}

/** Metres from the point to the polygon's edge, 0 inside it. */
internal fun distanceToRingM(
    p: LngLat,
    ring: Ring,
): Double =
    if (isInside(p, ring)) {
        0.0
    } else {
        ring.indices.minOf { i -> pointToSegmentM(p, ring[i], ring[(i + 1) % ring.size]) }
    }
