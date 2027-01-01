package ph.para.app.sheet

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp

/**
 * Lets a finger pull the sheet down and off. Rows too long for it scroll back to their top first.
 *
 * @param rise null for a sheet that only a button closes.
 */
@Composable
internal fun Modifier.pullsOff(
    rise: Rise?,
    onClose: () -> Unit,
): Modifier {
    if (rise == null) return this
    val density = LocalDensity.current
    val currentOnClose by rememberUpdatedState(onClose)
    val pull = remember(rise, density) { Pull(rise, density) { currentOnClose() } }
    return onSizeChanged { pull.heightPx = it.height }
        .pointerInput(pull) { awaitEachGesture { holds(pull) } }
        .nestedScroll(pull)
        .draggable(
            state = rememberDraggableState { pull.by(it) },
            orientation = Orientation.Vertical,
            onDragStopped = { pull.letGo(it) },
        )
}

private suspend fun AwaitPointerEventScope.holds(pull: Pull) {
    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
    pull.isHeld = true
    try {
        do {
            val touches = awaitPointerEvent(PointerEventPass.Initial).changes
        } while (touches.any { it.pressed })
    } finally {
        pull.isHeld = false
    }
}

/** A finger's pull in pixels, on the sheet itself or through the rows that scroll in it. */
private class Pull(
    private val rise: Rise,
    private val density: Density,
    private val onClose: () -> Unit,
) : NestedScrollConnection {
    /** The sheet's own. */
    var heightPx = 0

    /** TalkBack and a mouse's wheel scroll the rows with no finger to let the sheet go again. */
    var isHeld = false

    fun by(downPx: Float): Float = with(density) { rise.pullBy(downPx.toDp().value).dp.toPx() }

    suspend fun letGo(downPxASecond: Float) {
        val heightDp = with(density) { heightPx.toDp().value }
        if (rise.letGo(density.upwards(downPxASecond), heightDp)) onClose()
    }

    /** Back up before the rows scroll. */
    override fun onPreScroll(
        available: Offset,
        source: NestedScrollSource,
    ): Offset {
        val isBackUp =
            isHeld && source == NestedScrollSource.UserInput && available.y < 0 && rise.isPulled
        return if (isBackUp) Offset(0f, by(available.y)) else Offset.Zero
    }

    /** Down with what the rows, at their top, have no use for. */
    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
    ): Offset {
        val isDown = isHeld && source == NestedScrollSource.UserInput && available.y > 0
        return if (isDown) Offset(0f, by(available.y)) else Offset.Zero
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        if (!rise.isPulled) return Velocity.Zero
        letGo(available.y)
        return available
    }
}
