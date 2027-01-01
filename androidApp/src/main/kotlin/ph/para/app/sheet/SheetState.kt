package ph.para.app.sheet

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import ph.para.app.design.ParaMotion

private const val UNMEASURED = -1f

/**
 * Where a sheet stands. It rests where it was left, and follows a finger between its heights.
 *
 * @param hasTwoRests rests whole or at Low, and never between.
 */
@Stable
internal class SheetState(
    opensAt: SheetRest,
    val hasTwoRests: Boolean = false,
) {
    var rest: SheetRest by mutableStateOf(opensAt)
        private set

    private val shown = Animatable(UNMEASURED)
    private var mapDp by mutableFloatStateOf(0f)
    private var heights by mutableStateOf(SheetHeights(0f, 0f))

    /** How much of it shows now, in dp, as it is dragged or glides. */
    val shownDp: Float
        get() = shown.value.coerceAtLeast(0f)

    /** How much of it shows once it rests, in dp. */
    val restingDp: Float
        get() = rest.shownDp(mapDp, heights)

    val isFull: Boolean
        get() = shown.value >= heights.full - 1

    /** Told how tall the map is, and what the sheet holds. The first time it stands there at once. */
    suspend fun measured(
        mapDp: Float,
        contentDp: Float?,
    ) {
        val isNew = shown.value == UNMEASURED
        this.mapDp = mapDp
        heights = sheetHeights(mapDp, contentDp)
        if (isNew) shown.snapTo(restingDp) else glide()
    }

    /** Follows a finger up by so many dp, or down. Returns how far it went before its end. */
    suspend fun dragBy(upDp: Float): Float {
        // A glide it is caught in goes on until it is told to stop.
        shown.stop()
        val from = shown.value
        shown.snapTo((from + upDp).coerceIn(heights.low, heights.full))
        return shown.value - from
    }

    /** @param velocity upwards, in dp a millisecond. */
    suspend fun letGo(velocity: Float) =
        goTo(restAfter(shown.value, velocity, mapDp, heights, hasTwoRests))

    suspend fun step() = goTo(stepFrom(rest, mapDp, heights, hasTwoRests))

    suspend fun goTo(rest: SheetRest) {
        this.rest = rest
        glide()
    }

    private suspend fun glide() {
        shown.animateTo(restingDp, tween(ParaMotion.SHEET_MS, easing = ParaMotion.enter))
    }
}

@Composable
internal fun rememberSheetState(
    opensAt: SheetRest,
    hasTwoRests: Boolean = false,
): SheetState {
    val saver =
        Saver<SheetState, Float>({ it.rest.toSaved() }, { SheetState(restOf(it), hasTwoRests) })
    return rememberSaveable(saver = saver) { SheetState(opensAt, hasTwoRests) }
}

private const val SAVED_LOW = 0f
private const val SAVED_FULL = 1f

private fun SheetRest.toSaved(): Float =
    when (this) {
        SheetRest.Low -> SAVED_LOW
        SheetRest.Full -> SAVED_FULL
        is SheetRest.Share -> ofMap
    }

private fun restOf(saved: Float): SheetRest =
    when (saved) {
        SAVED_LOW -> SheetRest.Low
        SAVED_FULL -> SheetRest.Full
        else -> SheetRest.Share(saved)
    }
