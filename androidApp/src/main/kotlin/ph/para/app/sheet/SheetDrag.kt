package ph.para.app.sheet

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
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
    DisposableEffect(state) { onDispose { state.isHeld = false } }
    val drag =
        rememberDraggableState { downPx -> state.dragBy(with(density) { -downPx.toDp().value }) }
    return watchedBy(fromList.finger)
        .pointerInput(state) {
            caught(state) {
                scope.launch {
                    // Time for a drag that this finger made to let the sheet go itself.
                    withFrameNanos {}
                    if (state.isCaught) state.letGo(Release(velocity = 0f, isStill))
                }
            }
        }.nestedScroll(fromList)
        .draggable(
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
 *
 * @param onLifted however the finger went, so that the sheet never stays between two rests.
 */
private suspend fun PointerInputScope.caught(
    state: SheetState,
    onLifted: () -> Unit,
) = awaitEachGesture {
    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
    if (!state.isCoasting) return@awaitEachGesture
    state.catch()
    var hasMoved = false
    do {
        val finger =
            awaitPointerEvent(PointerEventPass.Initial).changes.find { it.id == down.id }
        val moved = finger?.let { abs(it.position.y - down.position.y) } ?: 0f
        hasMoved = hasMoved || moved > viewConfiguration.touchSlop
        if (!hasMoved && finger?.pressed == false) finger.consume()
    } while (finger?.pressed == true)
    onLifted()
}

/** From pixels a second downwards, as a finger is measured, to dp a millisecond upwards. */
internal fun Density.upwards(velocityPx: Float): Float = -velocityPx.toDp().value / MS_PER_SECOND

/** A list's drag: up raises the sheet before the list scrolls, down lowers it once it is at its top. */
private class SheetScroll(
    private val state: SheetState,
    private val density: Density,
    private val isStill: () -> Boolean,
) : NestedScrollConnection {
    val finger = FingerDown()
    private var isMoved = false

    override fun onPreScroll(
        available: Offset,
        source: NestedScrollSource,
    ): Offset =
        if (isFinger(source) && available.y < 0 && !state.isFull) {
            move(available)
        } else {
            Offset.Zero
        }

    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
    ): Offset =
        if (isFinger(source) && available.y > 0) {
            move(available)
        } else {
            Offset.Zero
        }

    private fun isFinger(source: NestedScrollSource): Boolean =
        finger.isDown && source == NestedScrollSource.UserInput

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
