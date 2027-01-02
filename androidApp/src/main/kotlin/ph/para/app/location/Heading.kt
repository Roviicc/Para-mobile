package ph.para.app.location

import android.view.Surface
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlin.math.abs
import kotlin.math.atan2

private const val TURN_ROUND = 360f
private const val HALF_TURN = 180f

/** A phone has three directions, and so has the world: a matrix has a row for each of the world's. */
private const val WAYS = 3

/** A reading counts only past this from the last that did: the sensor shivers by a degree or two. */
private const val TURN_DEGREES = 3f

/** With no animations the map and the beam turn in steps this far apart, each at once. */
private const val STEP_DEGREES = 15f

/** How far round it is from one heading to another, the short way: less than nought is to the left. */
internal fun turnBetween(
    from: Float,
    to: Float,
): Float = (to - from + HALF_TURN).mod(TURN_ROUND) - HALF_TURN

/**
 * The readings that count as a turn, and the first.
 *
 * @param isStill asked for no animations. Asked again with each reading.
 */
internal fun Flow<Float>.inTurns(isStill: () -> Boolean): Flow<Float> =
    flow {
        var last: Float? = null
        collect { heading ->
            val least = if (isStill()) STEP_DEGREES else TURN_DEGREES
            if (last?.let { abs(turnBetween(it, heading)) < least } == true) return@collect
            last = heading
            emit(heading)
        }
    }

/**
 * The way the top of the screen faces, in degrees clockwise from north. Held upright, the top points
 * at the sky and the back of the phone forward, so the two are taken together: the heading is steady
 * however the phone is tipped.
 *
 * @param matrix the phone's three directions in the world's (east, north, up), as Android's
 *   `getRotationMatrixFromVector` gives it.
 * @param rotation how the screen is turned on the phone, one of [Surface]'s.
 */
internal fun headingOf(
    matrix: FloatArray,
    rotation: Int,
): Float {
    val (right, top, out) = List(WAYS) { way -> matrix[way] to matrix[way + WAYS] }
    val (east, north) =
        when (rotation) {
            Surface.ROTATION_90 -> right
            Surface.ROTATION_180 -> -top.first to -top.second
            Surface.ROTATION_270 -> -right.first to -right.second
            else -> top
        }
    val way = atan2(east - out.first, north - out.second)
    return Math.toDegrees(way.toDouble()).toFloat().mod(TURN_ROUND)
}
