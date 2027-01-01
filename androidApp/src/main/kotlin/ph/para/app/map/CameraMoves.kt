package ph.para.app.map

import android.graphics.PointF
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.Density
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import ph.para.shared.model.LngLat
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max

/** Farther out than this, 2 km to the website's scale bar, the map comes in to 200 m to it. */
private const val FAR_ZOOM = 11.8869
private const val STREETS_ZOOM = 15.2088

/** How long the website takes to go to the commuter when they ask, and to follow them after that. */
internal const val TO_COMMUTER_MS = 800
internal const val FOLLOW_MS = 400

/** How close the map is once it goes to the commuter. It comes closer only from far out. */
internal fun MapLibreMap.zoomToCommuter(): Double =
    cameraPosition.zoom.takeIf { it >= FAR_ZOOM } ?: STREETS_ZOOM

/**
 * Moves the camera onto a point, in the middle of what is not covered.
 *
 * @param ms how long it takes. Nought is at once.
 * @param onEnd it is there, or another move has taken over.
 */
internal fun MapLibreMap.goTo(
    point: LngLat,
    zoom: Double,
    roomPx: DoubleArray,
    ms: Int,
    onEnd: () -> Unit,
) {
    val there = camera().copy(middle = point, zoom = zoom)
    easeTo(there.toCameraPosition(roomPx), ms, onEnd)
}

internal fun MapLibreMap.easeTo(
    there: CameraPosition,
    ms: Int,
    onEnd: () -> Unit,
) {
    val update = CameraUpdateFactory.newCameraPosition(there)
    if (ms == 0) moveCamera(update, MoveEnd(onEnd)) else easeCamera(update, ms, MoveEnd(onEnd))
}

/** What no status bar or panel covers. */
internal fun MapLibreMap.sizeIn(
    room: MapRoom,
    density: Density,
): MapSize =
    with(density) {
        MapSize(
            wide = (width.toDp() - room.left).value.toDouble(),
            tall = (height.toDp() - room.top).value.toDouble(),
        )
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
    // A sheet at its full height leaves nothing.
    return Rect(left, top, width - right, max(top, height - roomPx.last().toFloat()))
}

/** Nearer than this, in pixels, the camera is there. */
private const val THERE_PX = 1f

/** Nearer than this, two zooms are one. */
private const val THERE_ZOOM = 0.01

/** Whether the camera has this point in the middle of what is not covered, and is as close. */
internal fun MapLibreMap.isOn(
    point: LngLat,
    zoom: Double,
    roomPx: DoubleArray,
): Boolean {
    val at = projection.toScreenLocation(LatLng(point.lat, point.lng))
    val middle = sightIn(roomPx).center
    val isAsClose = abs(cameraPosition.zoom - zoom) < THERE_ZOOM
    return isAsClose && hypot(at.x - middle.x, at.y - middle.y) < THERE_PX
}
