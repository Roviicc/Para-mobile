package ph.para.app.sheet

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import ph.para.app.design.LocalIsStill
import kotlin.math.abs

private const val MS_PER_SECOND = 1000f

/** Lets a finger anywhere on the sheet move it, and a list in it scroll once the sheet is full. */
@Composable
internal fun Modifier.sheetDrag(state: SheetState): Modifier {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val isStill by rememberUpdatedState(LocalIsStill.current)
    val fromList = remember(state, density) { SheetScroll(state, density) { isStill } }
    val drag =
        rememberDraggableState { downPx -> state.dragBy(with(density) { -downPx.toDp().value }) }
    return pointerInput(state) {
        caught(state) { scope.launch { state.letGo(Release(velocity = 0f, isStill)) } }
    }.nestedScroll(fromList).draggable(
        state = drag,
        orientation = Orientation.Vertical,
        onDragStopped = { velocityPx ->
            state.letGo(Release(density.upwards(velocityPx), isStill))
        },
    )
}

/**
 * A finger on a thrown sheet stops it where it is, as one stops a list. If it only came to do that,
 * nothing under it takes it for a tap.
 */
private suspend fun PointerInputScope.caught(
    state: SheetState,
    onLetGo: () -> Unit,
) = awaitEachGesture {
    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
    if (!state.isCoasting) return@awaitEachGesture
    state.hold()
    liftedInPlace(down)?.let {
        it.consume()
        onLetGo()
    }
}

/** The finger lifting where it came down, or null once it moves: then it drags the sheet. */
private suspend fun AwaitPointerEventScope.liftedInPlace(
    down: PointerInputChange,
): PointerInputChange? {
    while (true) {
        val finger =
            awaitPointerEvent(PointerEventPass.Initial).changes.find { it.id == down.id }
                ?: return null
        if (abs(finger.position.y - down.position.y) > viewConfiguration.touchSlop) return null
        if (finger.changedToUp()) return finger
    }
}

private fun Density.upwards(velocityPx: Float): Float = -velocityPx.toDp().value / MS_PER_SECOND

/** A list's drag: up raises the sheet before the list scrolls, down lowers it once it is at its top. */
private class SheetScroll(
    private val state: SheetState,
    private val density: Density,
    private val isStill: () -> Boolean,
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

    /** A throw carries the sheet, and past the top the list goes on with what is left of it. */
    override suspend fun onPreFling(available: Velocity): Velocity {
        if (!isMoved) return Velocity.Zero
        isMoved = false
        if (state.isFull) {
            state.goTo(SheetRest.Full)
            return Velocity.Zero
        }
        val speedLeft =
            state.letGo(
                Release(density.upwards(available.y), isStill(), hasList = true),
            )
        val leftPx = with(density) { -(speedLeft * MS_PER_SECOND).dp.toPx() }
        return available - Velocity(0f, leftPx)
    }

    private fun move(available: Offset): Offset {
        isMoved = true
        state.dragBy(with(density) { -available.y.toDp().value })
        return Offset(0f, available.y)
    }
}
