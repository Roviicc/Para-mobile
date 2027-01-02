package ph.para.app.location

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

/** What has come of asking where the commuter is. */
private enum class Asked { NotYet, Allowed, Refused }

/**
 * Holds where the commuter is and which way they face, once they ask. Kept in memory only, and read only while a screen
 * listens: leaving the app stops it at once.
 */
class LocationViewModel(
    private val source: LocationSource,
    private val compass: HeadingSource,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {
    private val asked = MutableStateFlow(Asked.NotYet)

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<LocationState> =
        asked
            .flatMapLatest(::stateWhen)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), LocationState.NotAsked)

    private val mutableFollow = MutableStateFlow(MapFollow.Away)

    /** Whether the map stays on the commuter, and how. */
    val follow: StateFlow<MapFollow> = mutableFollow.asStateFlow()

    private val isDotInSight = MutableStateFlow(false)

    /** Read where the compass is, and not where it is told. */
    @Volatile
    private var isStill = false

    /**
     * Which way the phone faces, in degrees clockwise from north. Null when it doesn't say. The
     * compass is read only while something shows it: the map is on the commuter, or their dot is in
     * sight.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    val heading: StateFlow<Float?> =
        combine(state, follow, isDotInSight) { at, follow, isInSight ->
            at is LocationState.At && (follow.isOnCommuter || isInSight)
        }.distinctUntilChanged()
            .flatMapLatest { isShown -> if (isShown) headings() else flowOf(null) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), null)

    private val mutableAsks = MutableStateFlow(0)

    /** How often they asked. */
    val asks: StateFlow<Int> = mutableAsks.asStateFlow()

    /** The commuter asked where they are. False when they must be asked for permission first. */
    fun locate(): Boolean = find(MapFollow.NorthUp)

    /**
     * They tapped the button: the map comes to them, then turns the way they face, then puts north
     * up again. False when they must be asked for permission first.
     */
    fun moveOn(): Boolean = find(follow.value.afterTap(canTurn = heading.value != null))

    private fun find(follow: MapFollow): Boolean {
        if (!source.isAllowed()) return false
        asked.value = Asked.Allowed
        mutableFollow.value = follow
        mutableAsks.update { it + 1 }
        return true
    }

    /** They answered the permission's question. Nothing but the dot needs a yes. */
    fun onPermissionAnswer() {
        if (!locate()) asked.value = Asked.Refused
    }

    /** The map goes elsewhere: moved by hand, or to a route they opened. */
    fun letGo() {
        mutableFollow.value = MapFollow.Away
    }

    /** @param isInSight their dot, or the beam from it, is on the screen. */
    fun onDotInSight(isInSight: Boolean) {
        isDotInSight.value = isInSight
    }

    /** @param isStill asked the phone for no animations. */
    fun onStillness(isStill: Boolean) {
        this.isStill = isStill
    }

    /** What it said before the app was left is not held to. */
    private fun headings(): Flow<Float?> =
        compass
            .headings()
            .inTurns { isStill }
            // Most readings are no turn, and go no farther than this.
            .flowOn(dispatcher)
            .map<Float, Float?> { it }
            .onStart { emit(null) }

    /** Worked out again each time the app comes back to the screen. */
    private fun stateWhen(asked: Asked): Flow<LocationState> =
        when (asked) {
            Asked.NotYet -> {
                flowOf(LocationState.NotAsked)
            }

            Asked.Refused -> {
                // They may have allowed it in the phone's settings since, and come back.
                flowOf(if (source.isAllowed()) LocationState.NotAsked else LocationState.Refused)
            }

            Asked.Allowed -> {
                if (source.isAllowed()) {
                    source.updates().map(::stateOf).onStart { emit(LocationState.Looking) }
                } else {
                    flowOf(LocationState.Refused)
                }
            }
        }

    private fun stateOf(update: LocationUpdate): LocationState =
        when (update) {
            is LocationUpdate.At -> {
                LocationState.At(
                    update.point,
                    update.accuracyM,
                    update.speedMps,
                )
            }

            LocationUpdate.TurnedOff -> {
                LocationState.TurnedOff
            }

            LocationUpdate.TurnedOn -> {
                LocationState.Looking
            }
        }
}
