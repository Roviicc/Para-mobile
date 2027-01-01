package ph.para.app.map

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

/**
 * Whether the map shows the whole of what is open. Opening something leaves the map where the
 * commuter had it: the owner's rule on the website. They ask for the whole of it. Only a route
 * opened from the routes near takes the map to the walk ([MapCameraViewModel.openNear]).
 */
@Stable
internal class Framing(
    isWhole: Boolean = false,
) {
    /** How many times it was asked for. The map frames what is open each time this goes up. */
    var asked by mutableIntStateOf(0)
        private set

    var isWhole by mutableStateOf(isWhole)
        private set

    fun ask() {
        asked += 1
        isWhole = true
    }

    /** Something else is open, or the map went elsewhere. */
    fun leave() {
        isWhole = false
    }
}

/**
 * Kept when the phone is turned, which frames nothing anew.
 *
 * @param opened what is open. Another one starts over, as the map has not been asked to show it.
 */
@Composable
internal fun rememberFraming(opened: Any?): Framing =
    rememberSaveable(opened, saver = Saver({ it.isWhole }, { Framing(isWhole = it) })) { Framing() }
