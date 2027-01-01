package ph.para.app.published

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import ph.para.shared.data.FileUnavailableException
import ph.para.shared.data.Freshness
import ph.para.shared.data.LoadedMap
import ph.para.shared.data.MapTooNewException
import ph.para.shared.data.PublishedMapSource
import ph.para.shared.data.UnreadableFileException
import ph.para.shared.domain.daysSincePublished
import ph.para.shared.model.PublishedMap
import kotlin.time.Clock

/** Holds the published map for every screen, so that none asks for it on its own. */
class PublishedMapViewModel(
    private val source: PublishedMapSource,
    private val clock: Clock,
) : ViewModel() {
    private val mutableState = MutableStateFlow<MapState>(MapState.Loading)
    val state: StateFlow<MapState> = mutableState.asStateFlow()

    private val patient = PatientAsking(source::mapRefusedFor)
    private var asking: Job? = null

    /**
     * Asks whether the map changed, each time the app comes to the front. The map on screen stays
     * until there is a better one.
     */
    fun refresh() {
        patient.isInFront.value = true
        if (asking?.isActive != true) ask()
    }

    /** The app is no longer in front. What was asked for still comes, and nothing more is asked. */
    fun leave() {
        patient.isInFront.value = false
    }

    /** Asks anew, as the commuter told it to, and gives up on an answer that is slow to come. */
    fun tryAgain() {
        asking?.cancel()
        ask()
    }

    private fun ask() {
        if (state.value is MapState.Failed) mutableState.value = MapState.Loading
        asking = viewModelScope.launch { patient.untilAnswered(::askOnce) }
    }

    private suspend fun askOnce() =
        try {
            source.map().collect { mutableState.value = stateOf(it, state.value) }
        } catch (none: FileUnavailableException) {
            mutableState.value = withoutAnAnswer(state.value, isRefused = none.askAgainIn != null)
        } catch (_: MapTooNewException) {
            mutableState.value = MapState.Failed(MapFailure.TooNew)
        } catch (_: UnreadableFileException) {
            mutableState.value = MapState.Failed(MapFailure.Unreadable)
        }

    private fun stateOf(
        loaded: LoadedMap,
        shown: MapState,
    ): MapState {
        // A phone too full to keep the newest map still holds an older copy. The one on screen is
        // never older than that, so it stays.
        val isOnlyTheCopy = loaded.freshness != Freshness.Fresh
        val map = if (isOnlyTheCopy && shown is MapState.Ready) shown.map else loaded.map
        if (map.directions.none { it.line != null }) return MapState.Empty
        return readyState(map, loaded.freshness)
    }

    /** A phone that could keep no copy at all still has the map it is showing. */
    private fun withoutAnAnswer(
        shown: MapState,
        isRefused: Boolean,
    ): MapState =
        when (shown) {
            is MapState.Ready -> {
                readyState(shown.map, Freshness.NotRefreshed)
            }

            MapState.Empty -> {
                shown
            }

            MapState.Loading, is MapState.Failed -> {
                MapState.Failed(if (isRefused) MapFailure.Busy else MapFailure.Unavailable)
            }
        }

    private fun readyState(
        map: PublishedMap,
        freshness: Freshness,
    ) = MapState.Ready(map, freshness, daysSincePublished(map.publishedAt, clock.now()))
}
