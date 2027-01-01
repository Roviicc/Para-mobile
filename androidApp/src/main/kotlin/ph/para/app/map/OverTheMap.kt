package ph.para.app.map

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import ph.para.app.locator.DOT_RADIUS
import ph.para.app.locator.LocatorDot
import ph.para.app.locator.MiddleGhost
import ph.para.shared.model.LngLat

/**
 * The commuter's dot, and the ghost of the middle in sight. They are drawn over the map and not by
 * it: one layer of its own that moved would have it draw all of itself again with every frame.
 */
@Composable
internal fun OverTheMap(
    camera: CameraWatch,
    contents: MapContents,
    ghost: GhostRound,
    isFollowing: Boolean,
) {
    val commuter = contents.commuter
    if (commuter != null) {
        LocatorDot(
            commuter = commuter,
            isFollowed = isFollowing,
            isSpent = ghost.isOut,
            pokes = camera.pokes,
            pick = contents.pick,
            place = { camera.placeOf(commuter.where.at) },
            onPoke = camera::onPoke,
        )
    }
    LaunchedEffect(ghost.isOut) { if (ghost.isOut) camera.look() }
    if (ghost.isOut) {
        MiddleGhost(
            flight = ghost.flight,
            isMapMoving = camera.isMovingNow,
            sight = { camera.sight },
            dotAt = { commuter?.let { camera.placeOf(it.where.at)?.middle } },
            onLanded = ghost::onLanded,
        )
    }
}

/**
 * Has the commuter's dot take the taps on it, each as it comes, while a drag that starts there still
 * moves the map.
 */
@Composable
internal fun Modifier.tapsOnDot(
    camera: CameraWatch,
    commuterAt: LngLat?,
): Modifier {
    val currentAt by rememberUpdatedState(commuterAt)
    return pointerInput(camera) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, PointerEventPass.Initial)
            val isOnDot = camera.isOnDot(down.position, currentAt, DOT_RADIUS.toPx())
            camera.takesDoubleTaps(!isOnDot)
            if (!isOnDot) return@awaitEachGesture
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val finger = event.changes.find { it.id == down.id } ?: return@awaitEachGesture
                val moved = (finger.position - down.position).getDistance()
                val isATap = event.changes.size == 1 && moved <= viewConfiguration.touchSlop
                if (!isATap) return@awaitEachGesture
            } while (finger.pressed)
            camera.onPoke()
        }
    }
}
