package ph.para.app.map

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalDensity
import org.maplibre.android.maps.MapView
import ph.para.app.design.LocalIsStill
import ph.para.app.location.MapFollow
import ph.para.shared.model.LngLat

/**
 * Keeps the camera on the commuter's dot, from fix to fix, and turned the way the phone faces where
 * they asked for that.
 *
 * @param follow whether the map is kept on them at all, and how.
 * @param heading read only while the map turns by it.
 * @param isHeld a finger is on the map.
 */
@Composable
internal fun KeptOn(
    mapView: MapView,
    commuterAt: LngLat?,
    follow: MapFollow,
    heading: () -> Float?,
    room: MapRoom,
    sheet: SheetFollow,
    isHeld: Boolean,
) {
    val density = LocalDensity.current
    val isStill = LocalIsStill.current
    val kept = rememberCommuterCamera()
    val keptAt = commuterAt.takeIf { follow.isOnCommuter }
    val turn = if (follow == MapFollow.Facing) heading() else null
    LaunchedEffect(mapView, commuterAt == null) {
        // Once they are found, "Where am I" puts north up, and MapLibre's own button is not needed.
        mapView.getMapAsync { it.uiSettings.isCompassEnabled = commuterAt == null }
    }
    // Again as another card covers more of the map, so that it never hides the dot, and once a
    // sheet rests or a finger lifts, for what that left to do.
    LaunchedEffect(mapView, keptAt, follow, turn, room, sheet.isMoving, isHeld) {
        if (keptAt == null) {
            kept.leave(isLetGo = !follow.isOnCommuter)
            sheet.inView.commuterFaces = null
            return@LaunchedEffect
        }
        if (isHeld) return@LaunchedEffect
        val view = CommuterView(keptAt, follow, turn, room)
        val isAsked = kept.isAsked(view)
        if (!isAsked && sheet.isMoving && !isStill) {
            // The sheet has the map on the dot, wherever that glides. What jumped is caught up with.
            sheet.inView.commuterFaces = turn?.toDouble()
            sheet.isLate = true
            kept.onSheetTakes(view)
            return@LaunchedEffect
        }
        val isOnWay = kept.isOnWay
        val ms = kept.msTo(view)
        mapView.getMapAsync {
            val to = kept.cameraOn(view, it.camera())
            sheet.inView.commuterFaces = to.bearing
            val roomPx = room.toPixels(density)
            val isThere = !sheet.isAppMoving && it.isOn(to, roomPx)
            if (isOnWay && isThere) return@getMapAsync
            // A sheet may take over from it, but not from the flight that was asked for, which a fix
            // or a turn on the way only bends.
            val onEnd = sheet.onAppMove(isFlight = isAsked || sheet.isInFlight)
            it.easeTo(to.toCameraPosition(roomPx), if (isStill) 0 else ms, onEnd)
        }
    }
}

/** Keeps how close they had it while the phone is turned. That alone says nothing of where they are. */
@Composable
private fun rememberCommuterCamera(): CommuterCamera {
    val nowMs = SystemClock::uptimeMillis
    val saver = Saver<CommuterCamera, Double>({ it.ownZoom }, { CommuterCamera(it, nowMs) })
    return rememberSaveable(saver = saver) { CommuterCamera(nowMs = nowMs) }
}

/** Ends the move that the app makes, so that MapLibre tells of what a finger does next. */
internal fun MapView.stop() = getMapAsync { it.cancelTransitions() }
