package ph.para.app.map

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import org.maplibre.android.maps.MapView
import ph.para.app.locator.BEAM_LONG
import ph.para.app.locator.DOT_RADIUS
import ph.para.app.locator.GlidingDot
import ph.para.app.locator.LocatorDot
import ph.para.app.locator.MiddleGhost

/**
 * The commuter's dot, and the ghost of the middle in sight. They are drawn over the map and not by
 * it: one layer of its own that moved would have it draw all of itself again with every frame.
 *
 * @param heading which way the phone faces. Read here alone, as it changes many times a second.
 */
@Composable
internal fun OverTheMap(
    camera: CameraWatch,
    contents: MapContents,
    dot: GlidingDot,
    ghost: GhostRound,
    follow: SheetFollow,
    isFollowing: Boolean,
    heading: () -> Float?,
) {
    val commuter = contents.commuter
    if (commuter != null) {
        LocatorDot(
            commuter = commuter,
            isFollowed = isFollowing,
            isSpent = ghost.isOut,
            pokes = camera.pokes,
            pick = contents.pick,
            heading = heading(),
            place = { dot.at?.let(camera::placeOf) },
            onPoke = camera::onPoke,
        )
    }
    LaunchedEffect(ghost.isOut, follow.isMoving) {
        // With a point of its own it stays on that, and there is nothing new to read.
        if (ghost.isOut && !follow.isMoving && follow.inView.ghostAt == null) camera.look()
    }
    if (ghost.isOut) {
        MiddleGhost(
            flight = ghost.flight,
            isMapMoving = camera.isMovingNow,
            sight = { camera.sight },
            at = {
                follow.inView.ghostAt
                    ?.let(camera::placeOf)
                    ?.middle ?: camera.sight?.center
            },
            dotAt = { dot.at?.let(camera::placeOf)?.middle },
            onLanded = ghost::onLanded,
        )
    }
}

/** Tells whether there is anything of the dot or its beam to see, as the map and the dot move. */
@Composable
internal fun WatchedDot(
    mapView: MapView,
    camera: CameraWatch,
    dot: GlidingDot,
    onDotInSight: (Boolean) -> Unit,
) {
    val currentOnDotInSight by rememberUpdatedState(onDotInSight)
    val aroundPx = with(LocalDensity.current) { BEAM_LONG.toPx() }
    LaunchedEffect(mapView, camera, dot) {
        snapshotFlow {
            val screen = Rect(0f, 0f, mapView.width.toFloat(), mapView.height.toFloat())
            val at = dot.at?.let(camera::placeOf)?.middle
            at != null && at in screen.inflate(aroundPx)
        }.collect { currentOnDotInSight(it) }
    }
}

/**
 * Has the commuter's dot take the taps on it, each as it comes, while a drag that starts there still
 * moves the map.
 *
 * @param onDown a finger came down anywhere on the map.
 */
@Composable
internal fun Modifier.tapsOnDot(
    camera: CameraWatch,
    dot: GlidingDot,
    onDown: () -> Unit,
): Modifier {
    val currentOnDown by rememberUpdatedState(onDown)
    return pointerInput(camera, dot) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, PointerEventPass.Initial)
            currentOnDown()
            val isOnDot = camera.isOnDot(down.position, dot.at, DOT_RADIUS.toPx())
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
