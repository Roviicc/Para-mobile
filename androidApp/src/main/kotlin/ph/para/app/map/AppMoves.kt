package ph.para.app.map

import androidx.compose.ui.unit.Density
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.maps.MapLibreMap
import ph.para.shared.model.LngLat
import kotlin.math.max

/** How long it takes to bring a route into sight whole. */
private const val OVERVIEW_MS = 700

/** Goes where the app takes the map by itself, in the time an overview takes. */
internal fun MapLibreMap.goTo(
    goal: CameraGoal,
    room: MapRoom,
    density: Density,
    follow: SheetFollow,
    isStill: Boolean,
) {
    when (goal) {
        // By whoever keeps the map on them.
        CameraGoal.Commuter -> {
            return
        }

        is CameraGoal.BackTo -> {
            val onEnd = follow.onAppMove(isFlight = true)
            val there = goal.camera.toCameraPosition(room.toPixels(density))
            easeTo(there, if (isStill) 0 else OVERVIEW_MS, onEnd)
        }

        is CameraGoal.TakeIn -> {
            takeIn(goal.points, room, density, follow, isStill)
        }
    }
}

/** Brings a trip, or a part of one, into sight above the sheet, which then keeps it so as it moves. */
internal fun MapLibreMap.takeIn(
    points: List<LngLat>,
    room: MapRoom,
    density: Density,
    follow: SheetFollow,
    isStill: Boolean,
) {
    val size = sizeIn(room, density)
    val above = room.bottom.value.toDouble()
    val trip = framedTrip(points, size, above)
    val whole = cameraOn(trip, size, above, camera()).camera
    val onEnd = follow.onAppMove(isFlight = true, trip)
    easeTo(whole.toCameraPosition(room.toPixels(density)), if (isStill) 0 else OVERVIEW_MS, onEnd)
}

/**
 * Goes to a place as the website does, out and in again when it is far.
 *
 * @param points what is to be in sight of it.
 * @param isStill asked for no animations: it is there at once.
 */
internal fun MapLibreMap.flyTo(
    points: List<LngLat>,
    room: MapRoom,
    density: Density,
    follow: SheetFollow,
    isStill: Boolean,
) {
    val size = sizeIn(room, density)
    val above = room.bottom.value.toDouble()
    val from = camera()
    val to = cameraOn(framedTrip(points, size, above), size, above, from).camera
    val there = to.toCameraPosition(room.toPixels(density))
    val onEnd = follow.onAppMove(isFlight = true)
    if (isStill) {
        easeTo(there, ms = 0, onEnd)
    } else {
        val (wide, tall) = with(density) { width.toDp().value to height.toDp().value }
        val ms = flightMs(from.middle, from.zoom, to.middle, to.zoom, max(wide, tall).toDouble())
        animateCamera(CameraUpdateFactory.newCameraPosition(there), ms, MoveEnd(onEnd))
    }
}
