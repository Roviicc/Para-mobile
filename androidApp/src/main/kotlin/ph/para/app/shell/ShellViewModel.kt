package ph.para.app.shell

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import ph.para.app.usage.TripWatch
import ph.para.shared.data.FileUnavailableException
import ph.para.shared.data.PublishedMapSource
import ph.para.shared.data.RefusedFileException
import ph.para.shared.model.Direction

private const val OPENED = "opened"

/**
 * Holds what is open over the map, and the line of the route that is.
 *
 * What was opened is kept when Android closes the app to make room, so a commuter who comes back
 * finds the route they left.
 */
class ShellViewModel(
    private val savedState: SavedStateHandle,
    private val source: PublishedMapSource,
    private val trips: TripWatch,
) : ViewModel() {
    /** Opened one over another, the newest last. The routes are under them all. */
    private val mutableOpened = MutableStateFlow(openedBefore())
    val opened: StateFlow<List<Destination>> = mutableOpened.asStateFlow()
    private val tries = MutableStateFlow(0)

    val destination: StateFlow<Destination> =
        opened
            .map { it.lastOrNull() ?: Destination.Routes }
            .stateIn(
                viewModelScope,
                SharingStarted.Eagerly,
                opened.value.lastOrNull() ?: Destination.Routes,
            )

    /** What Back would show. Null with nothing open, when Back leaves the app. */
    val behind: StateFlow<Destination?> =
        opened
            .map(::behindOf)
            .stateIn(viewModelScope, SharingStarted.Eagerly, behindOf(opened.value))

    /** The open route's full line. Loading, and not read, while no route is open. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val line: StateFlow<LineState> =
        combine(destination, tries) { open, _ -> open }
            .flatMapLatest(::lineOf)
            // Only while someone looks, so that a refused line is not asked for while the app is away.
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), LineState.Loading)

    /** The last line that came, which is not asked for again when the app comes back. */
    private var lastLine: LineState.Ready? = null

    /** Opens it over the rest. Tapped twice, it is opened once. */
    fun open(destination: Destination) {
        if (opened.value.lastOrNull() == destination) return
        setOpened(opened.value + destination)
        tellOfTrip(destination)
    }

    /** Turns what is open to another of its kind in its place, so that Back goes where it would have gone. */
    fun turnTo(destination: Destination) = setOpened(opened.value.dropLast(1) + destination)

    /** The routes under a finger on the map: the one there is, or a list of them to pick from. */
    fun openTapped(directions: List<Direction>) {
        if (directions.isEmpty()) {
            setOpened(emptyList())
            trips.onClose()
            return
        }
        val ids = directions.map { it.id }
        val isOneRoute = directions.distinctBy { it.routeId }.size == 1
        val tapped =
            if (isOneRoute) Destination.Route(ids.first()) else Destination.RoutesHere(ids)
        // Another tap on the map starts over, in place of what the last one opened.
        setOpened(listOf(tapped))
        tellOfTrip(tapped)
    }

    /** A trip opened over another closes that one. */
    private fun tellOfTrip(opened: Destination) =
        if (opened is Destination.Route) trips.onOpen() else trips.onClose()

    /** Closes the newest. With nothing opened there is nothing to close, and the app is left. */
    fun back() {
        setOpened(opened.value.dropLast(1))
        trips.onClose()
    }

    fun retryLine() {
        tries.value += 1
    }

    private fun lineOf(open: Destination): Flow<LineState> =
        when (open) {
            Destination.Routes, is Destination.RoutesHere, is Destination.Place -> {
                flowOf(LineState.Loading)
            }

            is Destination.Route -> {
                flow {
                    val last = lastLine?.takeIf { it.directionId == open.directionId }
                    emit(last ?: LineState.Loading)
                    if (last == null) readLine(open.directionId)
                }
            }
        }

    /**
     * A line that failed waits for the commuter to ask again. One refused for now has not failed: it
     * goes on loading, and is asked for again by itself.
     */
    private suspend fun FlowCollector<LineState>.readLine(directionId: String) {
        while (true) {
            val askAgainIn =
                try {
                    val line = LineState.Ready(directionId, source.lineFile(directionId))
                    lastLine = line
                    emit(line)
                    return
                } catch (none: FileUnavailableException) {
                    none.askAgainIn
                } catch (_: RefusedFileException) {
                    null
                }
            if (askAgainIn == null) {
                emit(LineState.Failed)
                return
            }
            delay(askAgainIn)
        }
    }

    private fun setOpened(now: List<Destination>) {
        mutableOpened.value = now
        savedState[OPENED] = Json.encodeToString(now)
    }

    private fun openedBefore(): List<Destination> {
        val saved = savedState.get<String>(OPENED) ?: return emptyList()
        return try {
            Json.decodeFromString(saved)
        } catch (_: SerializationException) {
            // Saved by a version of the app with other destinations: open at the routes.
            emptyList()
        }
    }
}

private fun behindOf(opened: List<Destination>): Destination? =
    if (opened.isEmpty()) null else opened.dropLast(1).lastOrNull() ?: Destination.Routes
