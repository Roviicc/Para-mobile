package ph.para.app.map

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import ph.para.app.locator.SoulFlight

/** Where the ghost of the middle in sight is in its round (use-routes-near.ts). */
@Stable
internal class GhostRound(
    private var wasAway: Boolean,
) {
    /** The flight it is on. Null while it rests, or is in the dot. */
    var flight by mutableStateOf<SoulFlight?>(null)
        private set

    /** Out of the dot, and seen. The dot lies still and grey for as long. */
    var isOut by mutableStateOf(wasAway)
        private set

    /** @param isCardOpen it can't be seen to fly under a card, nor is it there. */
    fun follow(
        isAway: Boolean,
        isCardOpen: Boolean,
    ) {
        if (isAway != wasAway) flight = if (isAway) SoulFlight.Out else SoulFlight.Home
        wasAway = isAway
        if (isCardOpen) flight = null
        isOut = !isCardOpen && (isAway || flight == SoulFlight.Home)
    }

    fun onLanded() {
        if (flight == SoulFlight.Home) isOut = false
        flight = null
    }
}

@Composable
internal fun rememberGhostRound(contents: MapContents): GhostRound {
    val round = remember { GhostRound(wasAway = contents.isFromMiddle) }
    round.follow(contents.isFromMiddle, contents.isCardOpen)
    return round
}
