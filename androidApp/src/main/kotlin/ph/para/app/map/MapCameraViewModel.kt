package ph.para.app.map

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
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
        visit.onRest(camera)
    }

    private val mutableGoal = MutableStateFlow<CameraGoal?>(null)

    /** Where the app takes the map next. Null while it is left alone. */
    internal val goal: StateFlow<CameraGoal?> = mutableGoal.asStateFlow()

    /** The map has set out for that goal. */
    internal fun onSetOut(goal: CameraGoal) {
        mutableGoal.compareAndSet(expect = goal, update = null)
        mutableIsOnItsWay.value = false
    }

    private val mutableIsOnItsWay = MutableStateFlow(false)

    /** From a route near opened until the map has set out for the walk to it. */
    internal val isOnItsWay: StateFlow<Boolean> = mutableIsOnItsWay.asStateFlow()

    private val visit = NearVisit()
    private var working: Job? = null

    /**
     * The app has taken the map off where the routes near are listed from, and not brought it back
     * yet.
     */
    val isAway: Boolean
        get() = visit.isOn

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
        // In the middle of what is in sight, whatever covers the rest of the map by then.
        visit.open(camera.value?.copy(middle = start).takeIf { near.isFromMiddle })
        mutableIsOnItsWay.value = true
        working?.cancel()
        working =
            viewModelScope.launch {
                val points = withContext(dispatcher) { walkAndAhead(start, way, hotspots) }
                mutableGoal.value = CameraGoal.TakeIn(points)
            }
    }

    /** No card is open any more. The map goes back, so that the routes near read as they did. */
    internal fun closeCards() {
        working?.cancel()
        mutableIsOnItsWay.value = false
        mutableGoal.value = visit.close()
    }

    /** The commuter moved the map, or asked for something else on it. */
    internal fun onTakenElsewhere() {
        visit.onTakenElsewhere()
        if (!visit.isOn) mutableGoal.value = null
    }

    /** The map is kept on the commuter from now on. */
    internal fun onFollowing() = visit.onFollowing()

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
