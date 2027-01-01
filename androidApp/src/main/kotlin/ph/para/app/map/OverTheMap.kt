package ph.para.app.map

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import ph.para.app.locator.LocatorDot
import ph.para.app.locator.MiddleGhost

/**
 * The commuter's dot, and the ghost of the middle in sight. They are drawn over the map and not by
 * it: one layer of its own that moved would have it draw all of itself again with every frame.
 */
@Composable
internal fun OverTheMap(
    camera: CameraWatch,
    contents: MapContents,
    isFollowing: Boolean,
    onPoke: () -> Unit,
) {
    val isAway = contents.isFromMiddle
    var wasAway by remember { mutableStateOf(isAway) }
    var isHoming by remember { mutableStateOf(false) }
    if (wasAway != isAway) {
        wasAway = isAway
        isHoming = !isAway
    }
    val isOut = (isAway || isHoming) && !contents.isCardOpen
    // Under a card it can't be seen to fly.
    if (!isOut) isHoming = false
    val commuter = contents.commuter
    if (commuter != null) {
        LocatorDot(
            commuter = commuter,
            isFollowed = isFollowing,
            isSpent = isOut,
            pokes = camera.pokes,
            pick = contents.pick,
            place = { camera.placeOf(commuter.where.at) },
            onPoke = onPoke,
        )
    }
    if (isOut) {
        MiddleGhost(
            isAway = isAway,
            isMapMoving = camera.isMovingNow,
            middle = { camera.middle },
            dotAt = { commuter?.let { camera.placeOf(it.where.at)?.middle } },
            onHome = { isHoming = false },
        )
    }
}
