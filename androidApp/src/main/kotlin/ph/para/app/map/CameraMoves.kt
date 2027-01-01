package ph.para.app.map

import android.graphics.PointF
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import ph.para.shared.model.LngLat
import kotlin.math.roundToInt

/** Farther out than this, 2 km to the website's scale bar, the map comes in to 200 m to it. */
private const val FAR_ZOOM = 11.8869
private const val STREETS_ZOOM = 15.2088

/**
 * Moves the camera onto a point, in the middle of what is not covered. It comes closer only from
 * far out.
 */
internal fun MapLibreMap.goTo(
    point: LngLat,
    roomPx: DoubleArray,
) {
    val zoom = cameraPosition.zoom.takeIf { it >= FAR_ZOOM } ?: STREETS_ZOOM
    val there = camera().copy(middle = point, zoom = zoom)
    easeCamera(CameraUpdateFactory.newCameraPosition(there.toCameraPosition(roomPx)))
}

/** How much room is left round what is framed, for its labels too. */
private val FRAME_ROOM = 56.dp

/** Brings all these points into sight, in what is not covered. */
internal fun MapLibreMap.frame(
    points: List<LngLat>,
    roomPx: DoubleArray,
    density: Density,
) {
    val around = with(density) { FRAME_ROOM.roundToPx() }
    val bounds = LatLngBounds.Builder().includes(points.map { LatLng(it.lat, it.lng) }).build()
    val edges = roomPx.map { it.roundToInt() + around }.toIntArray()
    // Measured from a level map, as the edges are the whole map's and not the last move's.
    val whole = getCameraForLatLngBounds(bounds, edges) ?: return
    easeCamera(CameraUpdateFactory.newCameraPosition(whole))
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
    val (left, top, right) = roomPx.map { it.toFloat() }
    val bottom = roomPx.last().toFloat()
    val middle = PointF((left + width - right) / 2, (top + height - bottom) / 2)
    return projection
        .fromScreenLocation(
            middle,
        ).let { LngLat(lng = it.longitude, lat = it.latitude) }
}
