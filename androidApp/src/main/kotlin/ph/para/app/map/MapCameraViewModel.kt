package ph.para.app.map

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Keeps what part of the map is in sight while the phone is turned.
 *
 * In memory only. Android writes what a screen saves of itself to the phone's storage, and the
 * middle of the map may be where the commuter is.
 */
class MapCameraViewModel : ViewModel() {
    private val mutableCamera = MutableStateFlow(MapCamera.MetroManila)
    val camera: StateFlow<MapCamera> = mutableCamera.asStateFlow()

    fun onCameraRest(camera: MapCamera) {
        mutableCamera.value = camera
    }
}
