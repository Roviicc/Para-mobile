package ph.para.app.sheet

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput

/**
 * Whether a finger is on a sheet. TalkBack and a mouse's wheel scroll the rows in it as a finger
 * does, but never let go, which is what sends a sheet to its rest. So they don't move it.
 */
internal class FingerDown {
    var isDown = false
        private set

    suspend fun watch(pointers: PointerInputScope) =
        pointers.awaitEachGesture {
            // Before the rows have it, so that it is known of before they scroll.
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            isDown = true
            try {
                do {
                    val touches = awaitPointerEvent(PointerEventPass.Initial).changes
                } while (touches.any { it.pressed })
            } finally {
                isDown = false
            }
        }
}

internal fun Modifier.watchedBy(finger: FingerDown): Modifier =
    pointerInput(finger) { finger.watch(this) }
