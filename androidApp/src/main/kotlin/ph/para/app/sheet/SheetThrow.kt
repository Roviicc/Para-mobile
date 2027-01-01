package ph.para.app.sheet

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

private const val NANOS_PER_MS = 1_000_000f

/** A list that takes so much less than it was given is at its end. */
private const val AT_END_PX = 0.5f

/** A sheet and the list in it, which move as one under a finger on the sheet and once it lets go. */
internal class SheetThrow(
    private val state: SheetState,
    private val list: ScrollableState?,
    private val density: Density,
) {
    private var listCoast: Job? = null

    /** How far a finger on the sheet has taken the list, past the sheet's full height. */
    private var beyondPx = 0f

    /** The list goes on by itself from a finger on the sheet. */
    val isListCoasting: Boolean
        get() = listCoast?.isActive == true

    fun stopList() {
        listCoast?.cancel()
        listCoast = null
    }

    /** Follows a finger on the sheet itself, in pixels. What it goes past full is the list's. */
    fun dragBy(upPx: Float) {
        val backPx = if (upPx < 0) max(upPx, -beyondPx) else 0f
        if (backPx < 0) {
            list?.dispatchRawDelta(backPx)
            beyondPx += backPx
        }
        val up = with(density) { (upPx - backPx).toDp().value }
        val leftPx = with(density) { (up - state.dragBy(up)).dp.toPx() }
        if (leftPx > 0) beyondPx += list?.dispatchRawDelta(leftPx) ?: 0f
    }

    /** @param velocity the finger's, upwards, in dp a millisecond. */
    suspend fun letGo(velocity: Float) {
        stopList()
        val isInList = beyondPx > 0
        beyondPx = 0f
        if (isInList && velocity < 0) backUpTheList(velocity) else onwards(velocity)
    }

    private suspend fun onwards(velocity: Float) =
        coroutineScope {
            val hasArrived =
                state.letGo(Release(velocity, listRoomDp())) { landing ->
                    val coast = landing.list
                    if (list != null && coast != null) listCoast = launch { list.goOn(coast) }
                }
            if (!hasArrived) stopList()
        }

    /** To its top, from where the sheet comes down with the speed that is left. */
    private suspend fun backUpTheList(velocity: Float) {
        state.goTo(SheetRest.Full)
        val coast = ListCoast(afterMs = 0, dp = velocity * COAST_REACH_MS)
        var speedLeft = 0f
        coroutineScope {
            listCoast = launch { speedLeft = -velocity * (list?.goOn(coast) ?: 0f) }
        }
        if (speedLeft >= CARRY_SPEED) onwards(-speedLeft)
    }

    /** At the sheet's full height, when the list no longer ends with room for what is hidden now. */
    private fun listRoomDp(): Float {
        val room = with(density) { (list?.roomBelowPx() ?: 0f).toDp().value }
        return (room - state.hiddenDp).coerceAtLeast(0f)
    }

    /**
     * Timed from the release, as the sheet is, and not from when the sheet is seen to arrive: a late
     * frame would show as a stop between the two.
     *
     * @return the share of its speed that is left as it comes to the list's end. Nought short of that.
     */
    private suspend fun ScrollableState.goOn(coast: ListCoast): Float {
        // As slow as the phone has its animations. With none, it is at its end at once.
        val scale = currentCoroutineContext()[MotionDurationScale]?.scaleFactor ?: 1f
        val px = with(density) { coast.dp.dp.toPx() }
        val from = withFrameNanos { it }
        var ms = 0f
        while (ms < coast.afterMs * scale) ms = withFrameNanos { it - from } / NANOS_PER_MS
        var share = 0f
        var isAtEnd = false
        scroll {
            var gone = 0f
            while (share < 1 && !isAtEnd) {
                ms = withFrameNanos { it - from } / NANOS_PER_MS
                val passedMs = ms - coast.afterMs * scale
                share = if (scale == 0f) 1f else min(1f, passedMs / (FREE_COAST_MS * scale))
                val step = px * CoastEasing.transform(share) - gone
                val scrolled = scrollBy(step)
                gone += scrolled
                isAtEnd = abs(step - scrolled) > AT_END_PX
            }
        }
        return if (isAtEnd) (1 - share).pow(2) else 0f
    }
}

/** How much farther down it can be scrolled. Rows not laid out yet are taken to be like the others. */
internal fun ScrollableState.roomBelowPx(): Float =
    when (this) {
        is ScrollState -> (maxValue - value).toFloat()
        is LazyListState -> layoutInfo.roomBelowPx()
        else -> 0f
    }

private fun LazyListLayoutInfo.roomBelowPx(): Float {
    val last = visibleItemsInfo.lastOrNull() ?: return 0f
    val first = visibleItemsInfo.first()
    val end = last.offset + last.size
    val each = (end - first.offset).toFloat() / visibleItemsInfo.size
    val toCome = (totalItemsCount - 1 - last.index) * each
    return (end + toCome - (viewportEndOffset - afterContentPadding)).coerceAtLeast(0f)
}
