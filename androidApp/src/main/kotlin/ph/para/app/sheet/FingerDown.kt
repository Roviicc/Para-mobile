package ph.para.app.sheet

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * Whether a finger is on a sheet, and how fast it goes. TalkBack and a mouse's wheel scroll the rows
 * in it as a finger does, but never let go, which is what sends a sheet to its rest. So they don't
 * move it.
 */
internal class FingerDown {
    var isDown = false
        private set

    /** Where the sheet is, which moves under the finger. */
    var sheet: LayoutCoordinates? = null

    private val speed = FingerSpeed()

    /** Which finger it was, so that one that is gone takes nothing from the next. */
    private var fingers = 0

    /** As it lifted, in pixels a millisecond. */
    fun upwardsPxAMs(): Float = speed.upwards()

    suspend fun watch(pointers: PointerInputScope) =
        coroutineScope {
            try {
                pointers.awaitEachGesture {
                    // Before the rows have it, so that it is known of before they scroll.
                    val down = awaitFirstDown(requireUnconsumed = false, PointerEventPass.Initial)
                    isDown = true
                    val finger = ++fingers
                    speed.start(down.uptimeMillis, yOf(down))
                    do {
                        val touches = awaitPointerEvent(PointerEventPass.Initial).changes
                        touches.find { it.id == down.id }?.let(::follow)
                    } while (touches.any { it.pressed })
                    launch {
                        // The rows hear of its last move only after it has lifted.
                        withFrameNanos {}
                        if (finger == fingers) isDown = false
                    }
                }
            } finally {
                isDown = false
            }
        }

    private fun follow(change: PointerInputChange) =
        if (change.pressed) {
            speed.move(change.uptimeMillis, yOf(change))
        } else {
            speed.lift(change.uptimeMillis)
        }

    private fun yOf(change: PointerInputChange): Float =
        sheet?.takeIf { it.isAttached }?.localToRoot(change.position)?.y ?: change.position.y
}

internal fun Modifier.watchedBy(finger: FingerDown): Modifier =
    onPlaced { finger.sheet = it }.pointerInput(finger) { finger.watch(this) }
