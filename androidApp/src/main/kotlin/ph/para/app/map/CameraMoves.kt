package ph.para.app.map

import android.graphics.PointF
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import ph.para.shared.model.LngLat
import kotlin.math.max
import kotlin.math.roundToInt

/** Farther out than this, 2 km to the website's scale bar, the map comes in to 200 m to it. */
private const val FAR_ZOOM = 11.8869
private const val STREETS_ZOOM = 15.2088

/** How long the website takes to go to the commuter when they ask, and to follow them after that. */
internal const val TO_COMMUTER_MS = 800
internal const val FOLLOW_MS = 400

/** How long it takes to bring a route into sight whole. */
private const val OVERVIEW_MS = 700

/** How close the map is once it goes to the commuter. It comes closer only from far out. */
internal fun MapLibreMap.zoomToCommuter(): Double =
    cameraPosition.zoom.takeIf { it >= FAR_ZOOM } ?: STREETS_ZOOM

/**
 * Moves the camera onto a point, in the middle of what is not covered.
 *
 * @param ms how long it takes. Nought is at once.
 */
internal fun MapLibreMap.goTo(
    point: LngLat,
    zoom: Double,
    roomPx: DoubleArray,
    ms: Int,
) {
    val there = camera().copy(middle = point, zoom = zoom)
    easeTo(there.toCameraPosition(roomPx), ms)
}

private fun MapLibreMap.easeTo(
    there: CameraPosition,
    ms: Int,
) {
    val update = CameraUpdateFactory.newCameraPosition(there)
    if (ms == 0) moveCamera(update) else easeCamera(update, ms)
}

/** How close the map comes at most to take in a walk, as on the website. */
private const val WALK_ZOOM = 16.0

/** Goes where the app takes the map by itself, as long as it takes to an overview. */
internal fun MapLibreMap.goTo(
    goal: CameraGoal,
    roomPx: DoubleArray,
    density: Density,
    isStill: Boolean,
) {
    when (goal) {
        // By whoever keeps the map on them.
        CameraGoal.Commuter -> {
            return
        }

        is CameraGoal.BackTo -> {
            // In the room it had then, or the same place would lie elsewhere on the screen.
            val there = goal.camera.toCameraPosition(goal.camera.roomPx?.toDoubleArray() ?: roomPx)
            easeTo(there, if (isStill) 0 else OVERVIEW_MS)
        }

        is CameraGoal.TakeIn -> {
            val sight = sightIn(roomPx)
            val (wide, tall) =
                with(density) {
                    val around = FRAME_ROOM.toPx() * 2
                    (sight.width - around).toDp().value to (sight.height - around).toDp().value
                }
            val points =
                noCloserThan(
                    WALK_ZOOM,
                    goal.points,
                    wide.toDouble().coerceAtLeast(1.0),
                    tall.toDouble().coerceAtLeast(1.0),
                )
            frame(points, roomPx, density, isFlown = false, isStill)
        }
    }
}

/** How much room is left round what is framed, for its labels too. */
private val FRAME_ROOM = 56.dp

/**
 * Brings all these points into sight, in what is not covered.
 *
 * @param isFlown goes there as the website goes to a place, out and in again when it is far.
 * @param isStill asked for no animations: it is there at once.
 */
internal fun MapLibreMap.frame(
    points: List<LngLat>,
    roomPx: DoubleArray,
    density: Density,
    isFlown: Boolean,
    isStill: Boolean,
) {
    val around = with(density) { FRAME_ROOM.roundToPx() }
    val bounds = LatLngBounds.Builder().includes(points.map { LatLng(it.lat, it.lng) }).build()
    val edges = roomPx.map { it.roundToInt() + around }.toIntArray()
    // Measured from a level map, as the edges are the whole map's and not the last move's.
    val whole = getCameraForLatLngBounds(bounds, edges) ?: return
    if (isFlown && !isStill) {
        val (wide, tall) = with(density) { width.toDp().value to height.toDp().value }
        val to = whole.target?.let { LngLat(lng = it.longitude, lat = it.latitude) } ?: return
        val from = camera()
        val ms = flightMs(from.middle, from.zoom, to, whole.zoom, max(wide, tall).toDouble())
        animateCamera(CameraUpdateFactory.newCameraPosition(whole), ms)
    } else {
        easeTo(whole, if (isStill) 0 else OVERVIEW_MS)
    }
}

internal fun MapCamera.toCameraPosition(roomPx: DoubleArray): CameraPosition =
    CameraPosition
        .Builder()
        .target(LatLng(middle.lat, middle.lng))
        .zoom(zoom)
        .bearing(bearing)
        .tilt(tilt)
        .padding(roomPx)
        .build()

internal fun MapLibreMap.camera(): MapCamera {
    val position = cameraPosition
    val target = position.target ?: return MapCamera.MetroManila
    return MapCamera(
        middle = LngLat(lng = target.longitude, lat = target.latitude),
        zoom = position.zoom,
        bearing = position.bearing,
        tilt = position.tilt,
        roomPx = position.padding?.toList(),
    )
}

/** The point in the middle of what is not covered. */
internal fun MapLibreMap.middleOf(roomPx: DoubleArray): LngLat {
    val middle = sightIn(roomPx).center
    return projection
        .fromScreenLocation(PointF(middle.x, middle.y))
        .let { LngLat(lng = it.longitude, lat = it.latitude) }
}

/** What is not covered, in pixels. */
internal fun MapLibreMap.sightIn(roomPx: DoubleArray): Rect {
    val (left, top, right) = roomPx.map { it.toFloat() }
    return Rect(left, top, width - right, height - roomPx.last().toFloat())
}
