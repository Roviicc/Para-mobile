package ph.para.app.published

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ph.para.shared.data.FileUnavailableException
import ph.para.shared.data.Freshness
import ph.para.shared.data.LoadedMap
import ph.para.shared.data.MapTooNewException
import ph.para.shared.data.PublishedMapSource
import ph.para.shared.data.UnreadableFileException
import ph.para.shared.domain.daysSincePublished
import ph.para.shared.domain.isMapTooOld
import ph.para.shared.domain.isPublishedBefore
import ph.para.shared.model.PublishedMap
import kotlin.time.Clock
import kotlin.time.Instant

/** Holds the published map for every screen, so that none asks for it on its own. */
class PublishedMapViewModel(
    private val source: PublishedMapSource,
    private val clock: Clock,
) : ViewModel() {
    private val mutableState = MutableStateFlow<MapState>(MapState.Loading)
    val state: StateFlow<MapState> = mutableState.asStateFlow()

    private val isWarningClosed = MutableStateFlow(false)

    /**
     * Whether to warn that the map on screen is a copy nobody has been able to check for two weeks.
     * Closed, the warning is back the next time the app comes to the front.
     */
    val isTooOld: StateFlow<Boolean> =
        combine(state, isWarningClosed) { shown, isClosed ->
            val isOldCopy =
                shown is MapState.Ready && shown.freshness == Freshness.NotRefreshed &&
                    shown.isTooOld
            isOldCopy && !isClosed
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), false)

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
        isWarningClosed.value = false
    }

    fun closeWarning() {
        isWarningClosed.value = true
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
        if (loaded.freshness != Freshness.Fresh && shown is MapState.Ready &&
            !loaded.isNewerThan(shown)
        ) {
            // A phone too full to keep the newest map still holds an older copy, so the one on
            // screen stays. One that the daily check has kept since takes its place.
            val checkedAt = listOfNotNull(shown.checkedAt, loaded.checkedAt).maxOrNull()
            return readyState(shown.map, loaded.freshness, checkedAt)
        }
        if (loaded.map.directions.none { it.line != null }) return MapState.Empty
        return readyState(
            loaded.map,
            loaded.freshness,
            checkedAt =
                clock.now().takeIf { loaded.freshness == Freshness.Fresh } ?: loaded.checkedAt,
        )
    }

    /** A phone that could keep no copy at all still has the map it is showing. */
    private fun withoutAnAnswer(
        shown: MapState,
        isRefused: Boolean,
    ): MapState =
        when (shown) {
            is MapState.Ready -> {
                readyState(shown.map, Freshness.NotRefreshed, shown.checkedAt)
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
        checkedAt: Instant?,
    ): MapState.Ready {
        val now = clock.now()
        return MapState.Ready(
            map = map,
            freshness = freshness,
            daysOld = daysSincePublished(map.publishedAt, now),
            checkedAt = checkedAt,
            isTooOld = isMapTooOld(map.publishedAt, checkedAt, now),
        )
    }

    private fun LoadedMap.isNewerThan(shown: MapState.Ready): Boolean =
        isPublishedBefore(shown.map.publishedAt, map.publishedAt)
}
