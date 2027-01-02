package ph.para.app.sheet

import kotlin.math.max
import kotlin.math.min

/** Where a sheet rests: along the bottom, over the whole map, or showing a share of it. */
internal sealed interface SheetRest {
    data object Low : SheetRest

    data object Full : SheetRest

    data class Share(
        val ofMap: Float,
    ) : SheetRest
}

/** The least and the most of a sheet that shows, in dp. */
internal data class SheetHeights(
    val low: Float,
    val full: Float,
)

/** How much of a sheet shows at Low. */
internal const val LOW_DP = 80f

/** A sheet let go this close over Low goes to it. */
private const val LOW_MAGNET_DP = 80f

/** Faster than this, in dp a millisecond, a sheet with two rests goes the way it was flicked. */
private const val FLICK = 1.25f

/** How much of the map the handle's tap raises a sheet by. */
private const val STEP_SHARE = 1f / 3

/** On a map too short for it, such as a phone's on its side, Low is no more than this share. */
private const val LOW_AT_MOST_SHARE = 0.55f

/**
 * @param mapDp the map under the status bar.
 * @param contentDp the height of what the sheet holds, for one that is never taller than that.
 * @param aboveDp how much higher than the map a sheet goes that fills it: as high as the status bar,
 *   for one that goes to the screen's top.
 */
internal fun sheetHeights(
    mapDp: Float,
    contentDp: Float?,
    aboveDp: Float = 0f,
): SheetHeights {
    val full = if (contentDp == null || contentDp >= mapDp) mapDp + aboveDp else contentDp
    return SheetHeights(low = min(min(LOW_DP, mapDp * LOW_AT_MOST_SHARE), full), full = full)
}

/** How much of the sheet shows at a rest, in dp. */
internal fun SheetRest.shownDp(
    mapDp: Float,
    heights: SheetHeights,
): Float =
    when (this) {
        SheetRest.Low -> heights.low
        SheetRest.Full -> heights.full
        is SheetRest.Share -> (mapDp * ofMap).coerceIn(heights.low, heights.full)
    }

/** Where a sheet with any rest stands when it stops here: near Low at Low, and else where it is. */
internal fun restAt(
    shownDp: Float,
    mapDp: Float,
    heights: SheetHeights,
): SheetRest =
    when {
        shownDp >= heights.full - 1 -> SheetRest.Full
        shownDp <= heights.low + LOW_MAGNET_DP -> SheetRest.Low
        else -> SheetRest.Share(shownDp / max(mapDp, 1f))
    }

/**
 * Where a sheet with two rests goes when it is let go: the way it was flicked, or to the nearer.
 *
 * @param velocity upwards, in dp a millisecond.
 */
internal fun twoRestsAfter(
    shownDp: Float,
    velocity: Float,
    heights: SheetHeights,
): SheetRest =
    when {
        velocity >= FLICK -> SheetRest.Full
        velocity <= -FLICK -> SheetRest.Low
        shownDp < (heights.low + heights.full) / 2 -> SheetRest.Low
        else -> SheetRest.Full
    }

/** Where the handle's button takes a sheet: a third of the map up, and from the top down to Low. */
internal fun stepFrom(
    rest: SheetRest,
    mapDp: Float,
    heights: SheetHeights,
    hasTwoRests: Boolean,
): SheetRest {
    if (rest == SheetRest.Full) return SheetRest.Low
    val raised = rest.shownDp(mapDp, heights) + mapDp * STEP_SHARE
    val isAtTheTop = hasTwoRests || raised >= heights.full - 1
    return if (isAtTheTop) SheetRest.Full else SheetRest.Share(raised / mapDp)
}
