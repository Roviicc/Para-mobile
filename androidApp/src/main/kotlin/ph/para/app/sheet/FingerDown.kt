package ph.para.app.sheet

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * Whether a finger is on a sheet. TalkBack and a mouse's wheel scroll the rows in it as a finger
 * does, but never let go, which is what sends a sheet to its rest. So they don't move it.
 */
internal class FingerDown {
    var isDown = false
        private set

    /** Which finger it was, so that one that is gone takes nothing from the next. */
    private var fingers = 0

    suspend fun watch(pointers: PointerInputScope) =
        coroutineScope {
            try {
                pointers.awaitEachGesture {
                    // Before the rows have it, so that it is known of before they scroll.
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    isDown = true
                    val finger = ++fingers
                    do {
                        val touches = awaitPointerEvent(PointerEventPass.Initial).changes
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
}

internal fun Modifier.watchedBy(finger: FingerDown): Modifier =
    pointerInput(finger) { finger.watch(this) }
