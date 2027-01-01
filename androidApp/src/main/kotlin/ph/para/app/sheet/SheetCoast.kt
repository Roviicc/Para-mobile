package ph.para.app.sheet

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sign

/** A thrown sheet goes as far as the finger would have in this long, so twice as fast is twice as far. */
internal const val COAST_REACH_MS = 250

/** A coast's curve is a cube, so it starts at three times its average speed. */
private const val CUBE = 3

/** How much faster a coast starts than it is on average. */
internal const val COAST_STARTS_AT = CUBE

/** How long a coast takes that stops by itself. */
internal const val FREE_COAST_MS = CUBE * COAST_REACH_MS

/** Slower than this, in dp a millisecond, a sheet was put down and not thrown. */
internal const val LEAST_THROW = 0.1f

private const val ONE_THIRD = 1f / CUBE

/** 1 − (1 − t)³: it leaves at the finger's speed and slows to rest, with no bounce. */
internal val CoastEasing: Easing = CubicBezierEasing(ONE_THIRD, 1f, 2 * ONE_THIRD, 1f)

/**
 * The least speed, in dp a millisecond, that carries between a sheet and its list, which move as
 * one. A flick up this fast takes the sheet to its full height and on into the list, and a list that
 * reaches its top this fast brings the sheet down.
 */
internal const val CARRY_SPEED = 0.5f

/**
 * A finger letting a sheet go.
 *
 * @property velocity upwards, in dp a millisecond.
 * @property listRoomDp how much farther the list in it can be scrolled. Nought without a list.
 */
internal class Release(
    val velocity: Float,
    val listRoomDp: Float = 0f,
)

/** A move on a curve of its own. */
internal class Coast(
    val ms: Int,
    val easing: Easing,
)

/**
 * How a list goes on by itself from a finger on its sheet, for as long as a free coast.
 *
 * @property afterMs from the release, when the sheet is at its full height.
 * @property dp how far, down the list.
 */
internal class ListCoast(
    val afterMs: Int,
    val dp: Float,
)

/**
 * Where a sheet let go comes to rest, and how it gets there.
 *
 * @property coast null for the sheet's usual glide.
 * @property list null where its list stays as it is.
 */
internal class Landing(
    val rest: SheetRest,
    val coast: Coast? = null,
    val list: ListCoast? = null,
)

/**
 * Where a sheet with any rest goes when it is let go, as the website has it (sheet-coast.ts). A flick
 * up takes it all the way, and the list on from there. Slower, or down, it goes on from where the
 * finger left it, at the finger's speed, to where that stops.
 */
internal fun landingAfter(
    shownDp: Float,
    release: Release,
    mapDp: Float,
    heights: SheetHeights,
): Landing {
    val velocity = release.velocity
    val reach = if (abs(velocity) >= LEAST_THROW) velocity * COAST_REACH_MS else 0f
    val isCarried = reach > 0 && (velocity >= CARRY_SPEED || reach >= heights.full - shownDp)
    return if (isCarried) {
        ontoTheList(heights.full - shownDp, reach, release)
    } else {
        slowingDown(shownDp, reach, velocity, mapDp, heights)
    }
}

private fun slowingDown(
    shownDp: Float,
    reach: Float,
    velocity: Float,
    mapDp: Float,
    heights: SheetHeights,
): Landing {
    val stopsAt = (shownDp + reach).coerceIn(heights.low, heights.full)
    val rest = restAt(stopsAt, mapDp, heights)
    val travel = rest.shownDp(mapDp, heights) - shownDp
    // Low draws it in against the finger, or it is there already: no speed to start with.
    if (reach == 0f || abs(travel) < 1 || sign(travel) != sign(velocity)) return Landing(rest)
    // Drawn on by Low past its own coast, a slow throw still takes no longer than a free one.
    val ms = min(FREE_COAST_MS.toFloat(), CUBE * abs(travel) / abs(velocity))
    return Landing(rest, Coast(ms.roundToInt(), CoastEasing))
}

/**
 * Up to the full height at the finger's speed, which the list goes on at. The less there is left of
 * the list, the slower both arrive, and with none the sheet stops softly.
 */
private fun ontoTheList(
    travel: Float,
    reach: Float,
    release: Release,
): Landing {
    val speed = release.velocity
    val share = min(1f, release.listRoomDp / reach)
    val listDp = share * reach
    val coast =
        if (travel < 1) {
            null
        } else {
            val ms = min(FREE_COAST_MS.toFloat(), (CUBE - 2 * share) * travel / speed)
            Coast(ms.roundToInt(), easingBetween(speed, share * speed, travel / ms))
        }
    val list = ListCoast(coast?.ms ?: 0, listDp).takeIf { listDp >= 1 }
    return Landing(SheetRest.Full, coast, list)
}

/** Leaves at one speed and arrives at another, even between, for a way of this speed on average. */
private fun easingBetween(
    from: Float,
    to: Float,
    average: Float,
): Easing =
    CubicBezierEasing(
        ONE_THIRD,
        ONE_THIRD * from / average,
        2 * ONE_THIRD,
        1 - ONE_THIRD * to / average,
    )
