package ph.para.app.map

import android.content.ComponentCallbacks2
import android.content.res.Configuration
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import org.maplibre.android.maps.MapView

/**
 * Passes the screen's lifecycle to the map view, and the phone's word that it is short of memory.
 * The map can also leave the screen while the activity stays, so [destroy] steps down through
 * whatever has not been called yet.
 */
internal class MapViewLifecycle(
    private val mapView: MapView,
) : LifecycleEventObserver,
    ComponentCallbacks2 {
    private var reached = Lifecycle.State.INITIALIZED

    override fun onStateChanged(
        source: LifecycleOwner,
        event: Lifecycle.Event,
    ) {
        when (event) {
            // No saved state: the camera is kept by MapCameraViewModel.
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

    override fun onConfigurationChanged(newConfig: Configuration) = Unit

    override fun onTrimMemory(level: Int) {
        if (level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) freeMemory()
    }

    @Deprecated("Android 14 and newer say it through onTrimMemory alone.")
    override fun onLowMemory() = freeMemory()

    private fun freeMemory() {
        if (reached >= Lifecycle.State.CREATED) mapView.onLowMemory()
    }
}
