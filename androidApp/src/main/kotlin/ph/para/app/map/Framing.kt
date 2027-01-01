package ph.para.app.map

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Whether the map shows the whole of the open route, or was moved off it. */
@Stable
internal class Framing {
    /** How many times it was asked for. The map frames the route each time this goes up. */
    var asked by mutableIntStateOf(0)
        private set

    /** The commuter moved the map since. */
    var isMovedOff by mutableStateOf(false)
        private set

    fun ask() {
        asked += 1
        isMovedOff = false
    }

    fun onMoveByHand() {
        isMovedOff = true
    }
}
