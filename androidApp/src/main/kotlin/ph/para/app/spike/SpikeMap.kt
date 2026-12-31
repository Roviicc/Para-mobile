package ph.para.app.spike

import android.graphics.Color
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonSource
import ph.para.app.R
import ph.para.shared.data.BasemapStyle
import ph.para.shared.data.PublishedMapAddresses

private val METRO_MANILA = LatLng(14.60, 121.02)
private const val OPENING_ZOOM = 10.5

private const val OVERVIEW_WIDTH_DP = 2f
private const val LIT_WIDTH_DP = 5f

private const val OVERVIEWS = "spike-overviews"
private const val LIT_LINE = "spike-lit-line"

/**
 * Holds MapLibre's own view and passes the screen's lifecycle to it.
 *
 * Left for the real one: `onLowMemory`, and `onSaveInstanceState`, without which a rotation puts
 * the camera back where it opened.
 */
@Composable
fun SpikeMap(
    routes: SpikeRoutes,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val description = stringResource(R.string.spike_map)
    val mapView =
        remember {
            MapLibre.getInstance(context)
            MapView(context).also { it.drawSpike(routes) }
        }

    DisposableEffect(lifecycle, mapView) {
        val calls = MapViewLifecycle(mapView)
        lifecycle.addObserver(calls)
        onDispose {
            lifecycle.removeObserver(calls)
            calls.destroy()
        }
    }

    AndroidView(
        factory = { mapView },
        modifier = modifier.semantics { contentDescription = description },
    )
}

/**
 * Passes the screen's lifecycle to the map view. The map can also leave the screen while the
 * activity stays, so [destroy] steps down through whatever has not been called yet.
 */
private class MapViewLifecycle(
    private val mapView: MapView,
) : LifecycleEventObserver {
    private var reached = Lifecycle.State.INITIALIZED

    override fun onStateChanged(
        source: LifecycleOwner,
        event: Lifecycle.Event,
    ) {
        when (event) {
            Lifecycle.Event.ON_CREATE -> mapView.onCreate(null)
            Lifecycle.Event.ON_START -> mapView.onStart()
            Lifecycle.Event.ON_RESUME -> mapView.onResume()
            Lifecycle.Event.ON_PAUSE -> mapView.onPause()
            Lifecycle.Event.ON_STOP -> mapView.onStop()
            Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
            Lifecycle.Event.ON_ANY -> return
        }
        reached = event.targetState
    }

    fun destroy() {
        if (reached == Lifecycle.State.RESUMED) mapView.onPause()
        if (reached >= Lifecycle.State.STARTED) mapView.onStop()
        if (reached >= Lifecycle.State.CREATED) mapView.onDestroy()
        reached = Lifecycle.State.DESTROYED
    }
}

private fun MapView.drawSpike(routes: SpikeRoutes) {
    SpikeFrameLog().listenTo(this)
    getMapAsync { map ->
        map.cameraPosition =
            CameraPosition
                .Builder()
                .target(METRO_MANILA)
                .zoom(OPENING_ZOOM)
                .build()
        // The credits are words on the screen: Para's style file carries none for this button.
        map.uiSettings.isAttributionEnabled = false
        map.setStyle(
            Style
                .Builder()
                .fromUri(PublishedMapAddresses.styleUrl(BasemapStyle.Liberty))
                .withSources(
                    GeoJsonSource(OVERVIEWS, routes.overviews),
                    GeoJsonSource(LIT_LINE, routes.litLine),
                ).withLayers(overviewLayer(), litLayer()),
        )
    }
}

// Throwaway colours, only to tell the lines apart. The real ones are the owner's.
private fun overviewLayer(): LineLayer =
    LineLayer(OVERVIEWS, OVERVIEWS).withProperties(
        PropertyFactory.lineColor(
            Expression.match(
                Expression.get("mode"),
                Expression.color(Color.BLUE),
                Expression.stop("jeepney", Expression.color(Color.MAGENTA)),
            ),
        ),
        PropertyFactory.lineWidth(OVERVIEW_WIDTH_DP),
        PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
    )

private fun litLayer(): LineLayer =
    LineLayer(LIT_LINE, LIT_LINE).withProperties(
        PropertyFactory.lineColor(Color.RED),
        PropertyFactory.lineWidth(LIT_WIDTH_DP),
        PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
    )
