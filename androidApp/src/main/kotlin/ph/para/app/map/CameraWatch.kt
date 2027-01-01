package ph.para.app.map

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMap.OnCameraMoveStartedListener

/** What the map's camera does, for what moves with it. The one composable that owns the map has it. */
internal class CameraWatch {
    private val mutableView = MutableStateFlow<ChevronView?>(null)
    private val mutableIsMoving = MutableStateFlow(false)
    private val mutableTouches = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** What is in sight. Null until the map is there. */
    val view: StateFlow<ChevronView?> = mutableView.asStateFlow()
    val isMoving: StateFlow<Boolean> = mutableIsMoving.asStateFlow()

    /** A finger on the map, whether it moves it or not. */
    val touches: Flow<Unit> = mutableTouches.asSharedFlow()

    fun watch(map: MapLibreMap) {
        map.addOnCameraMoveStartedListener { reason ->
            mutableIsMoving.value = true
            if (reason == OnCameraMoveStartedListener.REASON_API_GESTURE) onTouch()
        }
        map.addOnCameraMoveListener { see(map) }
        map.addOnCameraIdleListener {
            mutableIsMoving.value = false
            see(map)
        }
        see(map)
    }

    fun onTouch() {
        mutableTouches.tryEmit(Unit)
    }

    private fun see(map: MapLibreMap) {
        val bounds = map.projection.visibleRegion.latLngBounds
        mutableView.value =
            ChevronView(
                west = bounds.longitudeWest,
                south = bounds.latitudeSouth,
                east = bounds.longitudeEast,
                north = bounds.latitudeNorth,
                zoom = map.cameraPosition.zoom,
            )
    }
}
