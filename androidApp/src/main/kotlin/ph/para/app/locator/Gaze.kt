package ph.para.app.locator

import androidx.compose.ui.geometry.Offset
import ph.para.shared.domain.nearestOnSegment
import ph.para.shared.model.LngLat
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** How long the dot looks at what was just picked. */
internal const val GAZE_MS = 3_000L

/** How far from the middle its eyes go, in the dp of a dot 24 across. */
private const val GAZE_DP = 3.5f

/** Nearer than this, it is there already, with nothing to look toward. */
private const val HERE_M = 2
private const val METRES_PER_DEGREE = 111_194.93

/**
 * Where its eyes go to look from one place at another, on the map north up (dot-gaze.ts). Null when
 * that is where it is.
 */
internal fun gazeToward(
    from: LngLat,
    to: LngLat,
): Offset? {
    val east = (to.lng - from.lng) * cos(Math.toRadians(from.lat))
    val north = to.lat - from.lat
    if (hypot(east, north) * METRES_PER_DEGREE < HERE_M) return null
    return gazeAlong(atan2(east, north))
}

/**
 * Where its eyes go to look one way.
 *
 * @param way clockwise from north, in radians.
 */
internal fun gazeAlong(way: Double): Offset =
    Offset((GAZE_DP * sin(way)).toFloat(), (-GAZE_DP * cos(way)).toFloat())

/** The point of these lines nearest a place: where on a route to look. Null with no line. */
internal fun nearestOn(
    lines: List<List<LngLat>>,
    place: LngLat,
): LngLat? {
    val shrink = cos(Math.toRadians(place.lat))
    val points =
        lines.asSequence().flatMap { line ->
            if (line.size < 2) {
                line
            } else {
                line.zipWithNext { from, to -> nearestOnSegment(place, from, to) }
            }
        }
    return points.minByOrNull { hypot((it.lng - place.lng) * shrink, it.lat - place.lat) }
}
