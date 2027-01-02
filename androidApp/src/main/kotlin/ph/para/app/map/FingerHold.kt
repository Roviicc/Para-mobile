package ph.para.app.map

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput

/**
 * Whether a finger is on the map, or has only just left it. The map is not moved after the commuter
 * meanwhile: MapLibre tells of no gesture that begins while the app moves the camera, and a map that
 * turns with the phone is moved all the time.
 */
@Stable
internal class FingerHold(
    private val onFirstDown: () -> Unit,
) {
    var isHeld by mutableStateOf(false)
        private set

    /** How often the last finger lifted. A tap may be over before anything is drawn. */
    var lifts by mutableIntStateOf(0)
        private set
    private var isDown = false

    fun onDown() {
        isDown = true
        isHeld = true
        onFirstDown()
    }

    fun onUp() {
        isDown = false
        lifts++
    }

    /** It lifted a little while ago, and what it did has been told. */
    fun onLifted() {
        if (!isDown) isHeld = false
    }
}

/** @param onDown the first finger came down. */
@Composable
internal fun rememberFingerHold(onDown: () -> Unit): FingerHold {
    val currentOnDown by rememberUpdatedState(onDown)
    val hold = remember { FingerHold { currentOnDown() } }
    LaunchedEffect(hold.lifts) {
        // MapLibre tells of a double tap after the frame in which the finger lifts.
        repeat(2) { withFrameNanos {} }
        hold.onLifted()
    }
    return hold
}

internal fun Modifier.heldBy(hold: FingerHold): Modifier =
    pointerInput(hold) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, PointerEventPass.Initial)
            hold.onDown()
            try {
                do {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                } while (event.changes.any { it.pressed })
            } finally {
                hold.onUp()
            }
        }
    }
