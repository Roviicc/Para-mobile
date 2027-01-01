package ph.para.app.map

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ph.para.app.near.NearRoutes
import ph.para.shared.domain.NearWay
import ph.para.shared.domain.walkAndAhead
import ph.para.shared.model.Hotspot

/**
 * Keeps what part of the map is in sight while the phone is turned.
 *
 * In memory only. Android writes what a screen saves of itself to the phone's storage, and the
 * middle of the map may be where the commuter is.
 */
class MapCameraViewModel(
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {
    private val mutableCamera = MutableStateFlow<MapCamera?>(null)

    /** Null until something says where the map opens. */
    val camera: StateFlow<MapCamera?> = mutableCamera.asStateFlow()

    /** Opens the map there, unless it is open already. */
    fun openAt(camera: MapCamera) {
        mutableCamera.compareAndSet(expect = null, update = camera)
    }

    fun onCameraRest(camera: MapCamera) {
        mutableCamera.value = camera
        if (owed == null && mutableGoal.value == null) isAway = false
    }

    private val mutableGoal = MutableStateFlow<CameraGoal?>(null)

    /** Where the app takes the map next. Null while it is left alone. */
    internal val goal: StateFlow<CameraGoal?> = mutableGoal.asStateFlow()

    /** The map has set out for its goal. */
    internal fun onSetOut() {
        mutableGoal.value = null
    }

    /** What is owed for the first route opened from the routes near, until no card is open. */
    private var owed: WayBack? = null

    /**
     * The app has taken the map off where the routes near are listed from, and not brought it back
     * yet. Where it rests meanwhile is no place to list them from.
     */
    var isAway = false
        private set

    /**
     * A route near was opened. The map takes in the walk to it and the first of its way, as the
     * website does (use-from-you-camera.ts).
     */
    internal fun openNear(
        near: NearRoutes,
        way: NearWay,
        hotspots: List<Hotspot>,
    ) {
        val start = near.at ?: return
        if (owed == null) {
            owed = if (near.isFromMiddle) camera.value?.let(WayBack::Camera) else WayBack.Commuter
        }
        isAway = true
        viewModelScope.launch {
            val points = withContext(dispatcher) { walkAndAhead(start, way, hotspots) }
            // Closed again before that was worked out.
            if (owed != null) mutableGoal.value = CameraGoal.TakeIn(points)
        }
    }

    /**
     * No card is open any more. The map goes back, so that the routes near read as they did.
     *
     * @return whether it is to go back to the commuter and follow them.
     */
    internal fun closeCards(): Boolean {
        val back = owed
        owed = null
        if (back is WayBack.Camera) mutableGoal.value = CameraGoal.BackTo(back.camera)
        return back == WayBack.Commuter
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

/** Where the map was as a route near was opened: on the commuter, or where they had moved it. */
private sealed interface WayBack {
    data object Commuter : WayBack

    class Camera(
        val camera: MapCamera,
    ) : WayBack
}
