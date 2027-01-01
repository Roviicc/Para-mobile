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
    private val mutableCamera = MutableStateFlow<MapCamera?>(null)

    /** Null until something says where the map opens. */
    val camera: StateFlow<MapCamera?> = mutableCamera.asStateFlow()

    /** Opens the map there, unless it is open already. */
    fun openAt(camera: MapCamera) {
        mutableCamera.compareAndSet(expect = null, update = camera)
    }

    fun onCameraRest(camera: MapCamera) {
        mutableCamera.value = camera
    }

    private val mutableHasOpened = MutableStateFlow(false)

    /**
     * Whether the map has been seen since the app started: drawn, or said to be missing its streets.
     * Kept here, a phone that is turned doesn't load it over again in front of the commuter.
     */
    val hasOpened: StateFlow<Boolean> = mutableHasOpened.asStateFlow()

    fun onOpened() {
        mutableHasOpened.value = true
    }
}
