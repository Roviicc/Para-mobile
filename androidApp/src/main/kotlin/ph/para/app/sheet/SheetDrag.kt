package ph.para.app.sheet

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch

private const val MS_PER_SECOND = 1000f

/** Lets a finger anywhere on the sheet move it, and a list in it scroll once the sheet is full. */
@Composable
internal fun Modifier.sheetDrag(state: SheetState): Modifier {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val fromList = remember(state, density) { SheetScroll(state, density, scope) }
    val drag =
        rememberDraggableState { downPx ->
            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                state.dragBy(with(density) { -downPx.toDp().value })
            }
        }
    return nestedScroll(fromList).draggable(
        state = drag,
        orientation = Orientation.Vertical,
        onDragStopped = { velocityPx -> state.letGo(density.upwards(velocityPx)) },
    )
}

private fun Density.upwards(velocityPx: Float): Float = -velocityPx.toDp().value / MS_PER_SECOND

/** A list's drag: up raises the sheet before the list scrolls, down lowers it once it is at its top. */
private class SheetScroll(
    private val state: SheetState,
    private val density: Density,
    private val scope: CoroutineScope,
) : NestedScrollConnection {
    private var isMoved = false

    override fun onPreScroll(
        available: Offset,
        source: NestedScrollSource,
    ): Offset =
        if (source == NestedScrollSource.UserInput && available.y < 0 && !state.isFull) {
            move(available)
        } else {
            Offset.Zero
        }

    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
    ): Offset =
        if (source == NestedScrollSource.UserInput && available.y > 0) {
            move(available)
        } else {
            Offset.Zero
        }

    override suspend fun onPreFling(available: Velocity): Velocity {
        if (!isMoved) return Velocity.Zero
        isMoved = false
        if (state.isFull) {
            // Raised all the way: the rest of the throw is the list's.
            state.goTo(SheetRest.Full)
            return Velocity.Zero
        }
        state.letGo(density.upwards(available.y))
        return available
    }

    private fun move(available: Offset): Offset {
        isMoved = true
        // At once, so that the next move finds the sheet where this one left it.
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            state.dragBy(with(density) { -available.y.toDp().value })
        }
        return Offset(0f, available.y)
    }
}
