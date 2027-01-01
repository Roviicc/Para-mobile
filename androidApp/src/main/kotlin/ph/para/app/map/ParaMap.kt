package ph.para.app.map

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMap.OnCameraMoveStartedListener
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import ph.para.app.R
import ph.para.shared.data.BasemapStyle
import ph.para.shared.data.PublishedMapAddresses
import ph.para.shared.model.Direction
import ph.para.shared.model.Line
import ph.para.shared.model.LngLat

private const val STREETS_ZOOM = 14.0

/**
 * The map: Para's basemap with every route on it. The only part of the app that touches MapLibre.
 *
 * It shows no credits of its own, as Para's style file carries none. Whoever places it shows them.
 *
 * @param lit the line of the route that is open, drawn over the others.
 * @param commuterAt where their dot is. Null draws none.
 * @param isFollowing keeps the camera on the dot.
 * @param opensAt where the camera is when the map is made. A later change moves nothing.
 * @param onCameraRest the camera came to rest, moved by the commuter or not.
 * @param onMoveByHand the commuter moved the map themselves, which the app's own moves never are.
 * @param onBasemapChange whether the streets under the routes could be had. Without them nothing is
 *   drawn, and MapLibre goes on asking by itself.
 */
@Composable
fun ParaMap(
    routes: List<Direction>,
    lit: Line?,
    commuterAt: LngLat?,
    isFollowing: Boolean,
    opensAt: MapCamera,
    onCameraRest: (MapCamera) -> Unit,
    onMoveByHand: () -> Unit,
    onBasemapChange: (isLoaded: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val description = stringResource(R.string.map_description)
    val mapView = rememberMapView()
    val currentOnCameraRest by rememberUpdatedState(onCameraRest)
    val currentOnMoveByHand by rememberUpdatedState(onMoveByHand)
    val currentOnBasemapChange by rememberUpdatedState(onBasemapChange)
    var style by remember(mapView) { mutableStateOf<Style?>(null) }

    DisposableEffect(mapView) {
        val onFail = MapView.OnDidFailLoadingMapListener { currentOnBasemapChange(false) }
        mapView.addOnDidFailLoadingMapListener(onFail)
        mapView.getMapAsync { map ->
            map.cameraPosition = opensAt.toCameraPosition()
            map.addOnCameraIdleListener { currentOnCameraRest(map.camera()) }
            map.addOnCameraMoveStartedListener { reason ->
                if (reason == OnCameraMoveStartedListener.REASON_API_GESTURE) currentOnMoveByHand()
            }
            // The credits are words on the screen: the style has none for this button to show.
            map.uiSettings.isAttributionEnabled = false
            map.setStyle(PublishedMapAddresses.styleUrl(BasemapStyle.Liberty))
            // Not setStyle's own callback: MapLibre drops that one when the style fails to load, and
            // would say nothing when it asks again and gets it.
            map.getStyle { loaded ->
                loaded.addRouteLayers()
                loaded.addCommuterLayer()
                style = loaded
                currentOnBasemapChange(true)
            }
        }
        onDispose { mapView.removeOnDidFailLoadingMapListener(onFail) }
    }

    LaunchedEffect(style, routes) {
        val drawnOn = style ?: return@LaunchedEffect
        drawnOn.showRoutes(withContext(Dispatchers.Default) { routeFeatures(routes) })
    }

    LaunchedEffect(style, lit) { style?.showLit(lit) }

    LaunchedEffect(style, commuterAt) { style?.showCommuter(commuterAt) }
    LaunchedEffect(mapView, commuterAt, isFollowing) {
        if (isFollowing && commuterAt != null) mapView.getMapAsync { it.goTo(commuterAt) }
    }

    AndroidView(
        factory = { mapView },
        modifier = modifier,
        // On the view itself, in place of the words MapLibre gives it.
        update = { it.contentDescription = description },
    )
}

/** MapLibre's own view, which lives as the screen does. */
@Composable
private fun rememberMapView(): MapView {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val mapView =
        remember(context) {
            MapLibre.getInstance(context)
            MapView(context)
        }

    DisposableEffect(lifecycle, mapView) {
        val calls = MapViewLifecycle(mapView)
        lifecycle.addObserver(calls)
        context.registerComponentCallbacks(calls)
        onDispose {
            context.unregisterComponentCallbacks(calls)
            lifecycle.removeObserver(calls)
            calls.destroy()
        }
    }
    return mapView
}

/** Moves the camera onto a point. It comes closer only when the streets can't be told apart. */
private fun MapLibreMap.goTo(point: LngLat) {
    val zoom = maxOf(cameraPosition.zoom, STREETS_ZOOM)
    easeCamera(CameraUpdateFactory.newLatLngZoom(LatLng(point.lat, point.lng), zoom))
}

private fun MapCamera.toCameraPosition(): CameraPosition =
    CameraPosition
        .Builder()
        .target(LatLng(middle.lat, middle.lng))
        .zoom(zoom)
        .bearing(bearing)
        .tilt(tilt)
        .build()

private fun MapLibreMap.camera(): MapCamera {
    val position = cameraPosition
    val target = position.target ?: return MapCamera.MetroManila
    return MapCamera(
        middle = LngLat(lng = target.longitude, lat = target.latitude),
        zoom = position.zoom,
        bearing = position.bearing,
        tilt = position.tilt,
    )
}
