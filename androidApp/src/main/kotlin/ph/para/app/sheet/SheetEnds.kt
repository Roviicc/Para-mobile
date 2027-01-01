package ph.para.app.sheet

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/** A finger that trembles at an end stays nearer to it than this, in dp, and reaches it once. */
private const val AWAY_DP = 16f

/** Tells each time a finger brings a sheet to its lowest or its full height, and not in between. */
internal class SheetEnds {
    /** The end it is at, or hardly off. Null in between. */
    private var at: SheetRest? = null
    private val mutableReached = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    val reached: Flow<Unit> = mutableReached.asSharedFlow()

    /** It goes to a rest with no finger to feel it. */
    fun goTo(rest: SheetRest) {
        at = rest.takeIf { it == SheetRest.Low || it == SheetRest.Full }
    }

    /** A finger has moved it, or the throw has come to rest. */
    fun onMove(
        fromDp: Float,
        toDp: Float,
        heights: SheetHeights,
    ) {
        // Whatever its rest is called, a sheet that stands at an end is not brought there.
        heights.endAt(fromDp)?.let { at = it }
        val end = heights.endAt(toDp)
        if (end != null && end != at) mutableReached.tryEmit(Unit)
        val isAway = toDp - heights.low > AWAY_DP && heights.full - toDp > AWAY_DP
        if (end != null || isAway) at = end
    }
}

private fun SheetHeights.endAt(shownDp: Float): SheetRest? =
    when {
        shownDp >= full -> SheetRest.Full
        shownDp <= low -> SheetRest.Low
        else -> null
    }
