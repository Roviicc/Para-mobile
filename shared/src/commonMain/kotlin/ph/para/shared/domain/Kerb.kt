package ph.para.shared.domain

import ph.para.shared.model.LngLat
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/*
 * The kerb a direction is boarded from: its babaan side, on the right of travel, whichever way it
 * goes. A route's line is drawn down the road's middle, so the kerb is a step out from it (the
 * website's kerb.ts).
 */

/** How far out from a route's line its kerb is: about a lane and a half. A guess until measured. */
internal const val KERB_M = 6.0

/**
 * How far each way its heading is read: a stretch of road, so that at a corner, or a few points
 * either side of it, the kerb is the road's and not one short step's.
 */
private const val HEADING_SPAN_M = 10.0

/** Less than this between the two ends of that stretch says no heading. */
private const val HEADING_M = 1

/**
 * Where a direction is boarded at `at`, the point its line is split at: [KERB_M] out on the right of
 * travel. `at` itself where the line gives no heading.
 *
 * @param ahead the line from there on. It may be empty, as may `behind`, which ends there.
 */
internal fun kerbOf(
    at: LngLat,
    ahead: List<LngLat>,
    behind: List<LngLat>,
): LngLat {
    val from = behind.takeIf { it.size > 1 }?.let { pointBeforeTheEnd(Track(it)) } ?: at
    val to = ahead.takeIf { it.size > 1 }?.let { pointAfterTheStart(Track(it)) } ?: at
    val shrink = cos(toRadians(at.lat))
    val east = (to.lng - from.lng) * shrink
    val north = to.lat - from.lat
    val length = hypot(east, north)
    if (length == 0.0 || haversine(from, to) < HEADING_M) return at
    // A quarter turn clockwise of the heading: its right.
    val step = KERB_M / M_PER_DEG / length
    return LngLat(at.lng + north * step / shrink, at.lat - east * step)
}

private fun pointBeforeTheEnd(line: Track): LngLat =
    line.pointAt(max(0.0, line.lengthM - HEADING_SPAN_M)).point

private fun pointAfterTheStart(line: Track): LngLat =
    line.pointAt(min(HEADING_SPAN_M, line.lengthM)).point
