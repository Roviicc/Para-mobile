package ph.para.shared.domain

import ph.para.shared.model.Bound
import ph.para.shared.model.LngLat
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/*
 * Whether a line goes a box's way as it passes. A box may say its bound, and a direction going the
 * other way does not stop there. The way is measured only along the box's own axis, so a road
 * running east-north-east is still northbound to a Northbound box.
 */

/** Which way a line goes past a box: the box's, the other, or neither for sure. */
internal enum class WayPast { ItsWay, OtherWay, Unclear }

/** How much of the line, centred on the pass, is read: the road at the box, then around it. */
private const val AT_BOX_M = 40.0
private const val AROUND_BOX_M = 120.0

private const val READ_EVERY_M = 10.0

/** Nearer than this to square across the box's axis, a line goes neither way for sure. */
private const val ACROSS_DEG = 15.0

private val LEAST_ALONG = sin(toRadians(ACROSS_DEG))

private fun wayFrom(
    a: LngLat,
    b: LngLat,
    bound: Bound,
): WayPast {
    val east = (b.lng - a.lng) * cos(toRadians(a.lat))
    val north = b.lat - a.lat
    val step =
        when (bound) {
            Bound.Northbound -> north
            Bound.Southbound -> -north
            Bound.Eastbound -> east
            Bound.Westbound -> -east
        }
    val length = hypot(east, north)
    val along = if (length == 0.0) step else step / length
    return when {
        abs(along) <= LEAST_ALONG -> WayPast.Unclear
        along > 0 -> WayPast.ItsWay
        else -> WayPast.OtherWay
    }
}

/**
 * Which way a line, in travel order, goes past a box of this bound on one pass of it.
 *
 * The box's, when it goes so for 40 m anywhere in the pass: a line may turn inside a long box. Else
 * the way of the road at the pass's middle, then of more of that road, then of the whole line from
 * end to end, but for a loop. A line that turns back on itself there is ridden both ways, so it is
 * unclear at once.
 */
internal fun wayPast(
    track: Track,
    pass: Span,
    bound: Bound,
    isLoop: Boolean,
): WayPast {
    val goesItsWay =
        generateSequence(pass.fromM + AT_BOX_M / 2) { it + READ_EVERY_M }
            .takeWhile { it <= pass.toM - AT_BOX_M / 2 }
            .any { wayOver(track, it, AT_BOX_M, bound) == WayPast.ItsWay }
    if (goesItsWay) return WayPast.ItsWay
    val atBox = wayOver(track, pass.middleM, AT_BOX_M, bound)
    val here =
        if (atBox == WayPast.Unclear) {
            wayOver(track, pass.middleM, AROUND_BOX_M, bound)
        } else {
            atBox
        }
    return when {
        here == null -> WayPast.Unclear
        here != WayPast.Unclear || isLoop -> here
        else -> wayFrom(track.points.first(), track.points.last(), bound)
    }
}

/** The way over so many metres around a place. Null where the line turns back on itself. */
private fun wayOver(
    track: Track,
    middleM: Double,
    spanM: Double,
    bound: Bound,
): WayPast? {
    // Moved along, not cut short, by a line's end: a box at the start is read on the road ahead.
    val fromM = max(0.0, min(middleM - spanM / 2, track.lengthM - spanM))
    val toM = min(track.lengthM, fromM + spanM)
    val a = track.pointAt(fromM).point
    val b = track.pointAt(toM).point
    return if (haversine(a, b) < (toM - fromM) / 2) null else wayFrom(a, b, bound)
}
