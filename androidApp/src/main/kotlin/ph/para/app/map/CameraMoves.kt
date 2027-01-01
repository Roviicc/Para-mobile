package ph.para.app.map

import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import ph.para.shared.model.LngLat

private const val STREETS_ZOOM = 14.0

/**
 * Moves the camera onto a point, in the middle of what is not covered. It comes closer only when the
 * streets can't be told apart.
 */
internal fun MapLibreMap.goTo(
    point: LngLat,
    roomPx: DoubleArray,
) {
    val there = camera().copy(middle = point, zoom = maxOf(cameraPosition.zoom, STREETS_ZOOM))
    easeCamera(CameraUpdateFactory.newCameraPosition(there.toCameraPosition(roomPx)))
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
