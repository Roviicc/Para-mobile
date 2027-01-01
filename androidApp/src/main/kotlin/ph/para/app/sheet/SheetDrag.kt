package ph.para.app.sheet

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import kotlin.math.abs

private const val MS_PER_SECOND = 1000f

/**
 * Lets a finger anywhere on the sheet move it, and the list in it scroll once the sheet is full. The
 * two move as one.
 *
 * @param list what scrolls in it. Null for nothing that a throw of the sheet would go on into.
 */
@Composable
internal fun Modifier.sheetDrag(
    state: SheetState,
    list: ScrollableState?,
): Modifier {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val throws = remember(state, list, density) { SheetThrow(state, list, density) }
    val fromList = remember(throws) { SheetScroll(state, throws, density) }
    DisposableEffect(state) { onDispose { state.isHeld = false } }
    val drag =
        rememberDraggableState { downPx -> throws.dragBy(-downPx) }
    return watchedBy(fromList.finger)
        .pointerInput(throws) {
            caught(state, throws, onCaught = { scope.launch { throws.stopList() } }) {
                scope.launch {
                    // Time for a drag that this finger made to let the sheet go itself.
                    withFrameNanos {}
                    if (state.isCaught) throws.letGo(velocity = 0f)
                }
            }
        }.nestedScroll(fromList)
        .draggable(
            state = drag,
            orientation = Orientation.Vertical,
            onDragStopped = { throws.letGo(fromList.upwards()) },
        )
}

/**
 * A finger on a thrown sheet stops it and its list where they are, as one stops a list. If it only came to do that,
 * nothing under it takes it for a tap.
 *
 * @param onCaught it is up to this to stop the list.
 * @param onLifted however the finger went, so that the sheet never stays between two rests.
 */
private suspend fun PointerInputScope.caught(
    state: SheetState,
    throws: SheetThrow,
    onCaught: () -> Unit,
    onLifted: () -> Unit,
) = awaitEachGesture {
    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
    if (!state.isCoasting && !throws.isListMoving) return@awaitEachGesture
    onCaught()
    if (state.isCoasting) state.catch()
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
    private val throws: SheetThrow,
    private val density: Density,
) : NestedScrollConnection {
    val finger = FingerDown()
    private var isMoved = false

    /** A finger has scrolled the list, and not TalkBack or a wheel. */
    private var isSwiped = false

    /** The list goes on by itself from a finger's swipe. */
    private var isFlung = false

    override fun onPreScroll(
        available: Offset,
        source: NestedScrollSource,
    ): Offset {
        if (!isFinger(source)) return Offset.Zero
        isSwiped = true
        return if (available.y < 0 && !state.isFull) move(available) else Offset.Zero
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

    /** The finger's speed as it lifted, in dp a millisecond. */
    fun upwards(): Float = with(density) { finger.upwardsPxAMs().toDp().value }

    private fun isFinger(source: NestedScrollSource): Boolean =
        finger.isDown && source == NestedScrollSource.UserInput

    /** A throw carries the sheet, which takes the list along once it is full. */
    override suspend fun onPreFling(available: Velocity): Velocity {
        val hasMoved = isMoved
        isFlung = isSwiped && (!hasMoved || state.isFull)
        isMoved = false
        isSwiped = false
        return when {
            !hasMoved -> {
                Velocity.Zero
            }

            state.isFull -> {
                state.goTo(SheetRest.Full)
                Velocity.Zero
            }

            else -> {
                throws.letGo(upwards())
                available
            }
        }
    }

    /** A list thrown back to its top brings the sheet down with the speed it has left. */
    override suspend fun onPostFling(
        consumed: Velocity,
        available: Velocity,
    ): Velocity {
        val isFast = density.upwards(available.y) <= -CARRY_SPEED
        // A finger that came down meanwhile keeps the sheet where it is.
        val isCarried = isFlung && state.isFull && isFast && !finger.isDown
        isFlung = false
        if (!isCarried) return Velocity.Zero
        throws.letGo(density.upwards(available.y))
        return available
    }

    private fun move(available: Offset): Offset {
        isMoved = true
        val upDp = with(density) { -available.y.toDp().value }
        val leftDp = upDp - state.dragBy(upDp)
        // What takes the sheet past its full height is the list's.
        val left = if (upDp > 0) with(density) { -leftDp.dp.toPx() } else 0f
        return Offset(0f, available.y - left)
    }
}
