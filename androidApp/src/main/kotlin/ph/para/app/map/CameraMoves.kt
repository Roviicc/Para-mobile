package ph.para.app.map

import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import ph.para.shared.model.LngLat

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
