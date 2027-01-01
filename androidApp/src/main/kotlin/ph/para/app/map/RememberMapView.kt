package ph.para.app.map

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import okhttp3.OkHttpClient
import org.koin.compose.koinInject
import org.maplibre.android.maps.MapView

/** MapLibre's own view, which lives as the screen does. */
@Composable
internal fun rememberMapView(): MapView {
    val context = LocalContext.current
    val client = koinInject<OkHttpClient>()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val mapView =
        remember(context) {
            startMapLibre(context, client)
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
