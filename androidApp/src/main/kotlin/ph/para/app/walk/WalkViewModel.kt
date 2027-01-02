package ph.para.app.walk

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ph.para.shared.domain.NearWay
import ph.para.shared.domain.StreetWalk
import ph.para.shared.domain.WalkToBoard
import ph.para.shared.domain.streetWalk
import ph.para.shared.domain.streetsAround
import ph.para.shared.domain.walkToBoard
import ph.para.shared.model.Direction
import ph.para.shared.model.LngLat
import ph.para.shared.model.PublishedMap
import ph.para.shared.model.WalkWay

/** A route opened from the routes near. In no data class, as it says where the commuter may be. */
private class OpenedNear(
    val start: LngLat,
    val way: NearWay,
)

private class Shown(
    val direction: Direction,
    val map: PublishedMap,
)

private class Found(
    val ends: WalkToBoard,
    val walk: StreetWalk,
)

/**
 * Holds the walk to a route opened from the routes near, for as long as its trip is open (the
 * website's use-from-you.ts and use-street-walk.ts). Vice Versa keeps it, to where the other way is
 * boarded. Another route, or a trip opened any other way, has none.
 *
 * In memory only, as it starts where the commuter may be. All of it is worked out on the phone.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class WalkViewModel(
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {
    private val opened = MutableStateFlow<OpenedNear?>(null)
    private val shown = MutableStateFlow<Shown?>(null)
    private val found = MutableStateFlow<Found?>(null)
    private var looking: Job? = null

    /** Null with no walk to draw. The straight line until the streets are looked at. */
    internal val walk: StateFlow<DrawnWalk?> =
        combine(opened, shown, ::Pair)
            .mapLatest { (near, trip) -> endsOf(near, trip) }
            // A full line that came in and is boarded at the same point keeps the walk found for it.
            .distinctUntilChanged()
            .combine(found) { ends, found ->
                when {
                    ends == null -> null
                    found?.ends == ends -> walkFound(ends, found.walk)
                    else -> walkBeforeLooking(ends)
                }
            }.flowOn(dispatcher)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), null)

    private fun endsOf(
        near: OpenedNear?,
        trip: Shown?,
    ): WalkToBoard? =
        if (near == null || trip == null || !near.isOf(trip.direction)) {
            null
        } else {
            walkToBoard(near.start, trip.direction, near.way, trip.map)
        }

    private fun OpenedNear.isOf(direction: Direction) = direction.routeId == way.direction.routeId

    /** A route near was tapped, and its trip opens in the same turn. */
    internal fun open(
        start: LngLat,
        way: NearWay,
    ) {
        opened.value = OpenedNear(start, way)
    }

    /**
     * What is open now.
     *
     * @param isTrip whether a trip is, which the map may not have yet.
     * @param direction the trip's, on its full line once that is read.
     */
    internal fun show(
        isTrip: Boolean,
        direction: Direction?,
        map: PublishedMap?,
    ) {
        shown.value = if (direction == null || map == null) null else Shown(direction, map)
        val isAnother = direction != null && opened.value?.isOf(direction) == false
        if (!isTrip || isAnother) opened.value = null
    }

    /**
     * The map has come to rest with its streets in, for a walk with these ends to be looked for along
     * them.
     *
     * @param loaded reads them. It is asked off the main thread.
     */
    internal fun onStreets(
        ends: WalkToBoard,
        loaded: () -> List<WalkWay>,
    ) {
        looking?.cancel()
        looking =
            viewModelScope.launch {
                val walk =
                    withContext(dispatcher) {
                        val (start, end) = ends
                        streetWalk(start, end, streetsAround(start, end, loaded()))
                    }
                found.value = Found(ends, walk)
            }
    }
}
