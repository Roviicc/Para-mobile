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
import kotlin.time.Clock

/** Holds the published map for every screen, so that none asks for it on its own. */
class PublishedMapViewModel(
    private val source: PublishedMapSource,
    private val clock: Clock,
) : ViewModel() {
    private val mutableState = MutableStateFlow<MapState>(MapState.Loading)
    val state: StateFlow<MapState> = mutableState.asStateFlow()

    private var asking: Job? = null

    /**
     * Asks whether the map changed: each time the app comes to the front, and when the commuter
     * tries again. The map on screen stays until there is a better one.
     */
    fun refresh() {
        if (asking?.isActive == true) return
        if (state.value is MapState.Failed) mutableState.value = MapState.Loading
        asking =
            viewModelScope.launch {
                try {
                    source.map().collect { mutableState.value = stateOf(it) }
                } catch (_: FileUnavailableException) {
                    mutableState.value = withoutAnAnswer(state.value)
                } catch (_: MapTooNewException) {
                    mutableState.value = MapState.Failed(MapFailure.TooNew)
                } catch (_: UnreadableFileException) {
                    mutableState.value = MapState.Failed(MapFailure.Unreadable)
                }
            }
    }

    private fun stateOf(loaded: LoadedMap): MapState {
        if (loaded.map.directions.none { it.line != null }) return MapState.Empty
        return MapState.Ready(
            map = loaded.map,
            freshness = loaded.freshness,
            daysOld = daysSincePublished(loaded.map.publishedAt, clock.now()),
        )
    }

    /** A phone too full to keep a copy still has the map it is showing. */
    private fun withoutAnAnswer(shown: MapState): MapState =
        when (shown) {
            is MapState.Ready -> shown.copy(freshness = Freshness.NotRefreshed)
            MapState.Empty -> shown
            MapState.Loading, is MapState.Failed -> MapState.Failed(MapFailure.Unavailable)
        }
}
