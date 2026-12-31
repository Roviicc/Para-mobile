package ph.para.shared.domain

import ph.para.shared.model.LngLat
import kotlin.math.abs

/**
 * A ride between two picks on a trip.
 *
 * @property before the line from where the direction leaves to the ride. Drawn pale.
 * @property ridden the ride itself, from its start to its end.
 * @property rest the line from the ride on to where the direction goes. Drawn pale.
 * @property metres its length, for its distance and a jeep's fare.
 * @property isBackwards its end comes before its start, so it runs back along the line.
 */
public data class Ride(
    val before: List<LngLat>,
    val ridden: List<LngLat>,
    val rest: List<LngLat>,
    val metres: Double,
    val from: LngLat,
    val at: LngLat,
    val isBackwards: Boolean,
)

/** Where a ride ends: at a row of the timeline, or at one of the trip's own ends. */
public sealed interface RideEnd {
    /** The Start, where the direction leaves. */
    public data object From : RideEnd

    /** The End, where it goes. */
    public data object To : RideEnd

    public data class Row(
        val id: String,
    ) : RideEnd
}

/** The ride from so many metres in to so many. Null for one of under a metre. */
internal fun rideAlong(
    track: Track,
    startM: Double,
    endM: Double,
): Ride? {
    if (abs(endM - startM) < SAME_M) return null
    val isBackwards = endM < startM
    val firstM = minOf(startM, endM)
    val lastM = maxOf(startM, endM)
    val first = track.pointAt(firstM)
    val last = track.pointAt(lastM)
    val points = track.points
    val ridden =
        listOf(first.point) +
            points.subList(first.vertexBefore + 1, last.vertexBefore + 1) +
            last.point
    return Ride(
        // Under a metre is a sliver the sums leave, not a line.
        before =
            if (firstM < SAME_M) {
                emptyList()
            } else {
                points.subList(0, first.vertexBefore + 1) + first.point
            },
        ridden = if (isBackwards) ridden.asReversed() else ridden,
        rest =
            if (track.lengthM - lastM < SAME_M) {
                emptyList()
            } else {
                listOf(last.point) + points.subList(last.vertexBefore + 1, points.size)
            },
        metres = lastM - firstM,
        from = if (isBackwards) last.point else first.point,
        at = if (isBackwards) first.point else last.point,
        isBackwards = isBackwards,
    )
}

/**
 * A ride round a loop: only ever forward, past the seam if it must, and the whole way round when
 * it ends where it starts.
 */
internal fun rideRound(
    track: Track,
    startM: Double,
    endM: Double,
): Ride? {
    val wholeM = closedRing(track.points).lengthM
    if (wholeM < SAME_M) return null
    val gapM = (endM - startM).mod(wholeM)
    val rideM = if (gapM < SAME_M) wholeM else gapM
    return rideAlong(Track(loopFrom(track.points, startM)), startM = 0.0, endM = rideM)
}

/** The line closed on its first point, so one that stops a few metres short is one ring. */
private fun closedRing(line: List<LngLat>): Track =
    Track(if (line.isEmpty() || line.first() == line.last()) line else line + line.first())

/** A closed line turned to leave from `metres` along it, and come back to the same point. */
internal fun loopFrom(
    line: List<LngLat>,
    metres: Double,
): List<LngLat> {
    if (line.size < 2) return line
    val ring = closedRing(line)
    val start = ring.pointAt(if (ring.lengthM > 0) metres.mod(ring.lengthM) else 0.0)
    val turned =
        listOf(start.point) +
            ring.points.drop(start.vertexBefore + 1) +
            ring.points.subList(1, start.vertexBefore + 1) +
            start.point
    // One that starts on a vertex would repeat it.
    return turned.filterIndexed { i, point -> i == 0 || point != turned[i - 1] }
}
