package ph.para.app.map

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import ph.para.shared.data.BasemapSource
import ph.para.shared.data.BasemapStyle
import ph.para.shared.data.FileUnavailableException
import ph.para.shared.data.KeptOfflineMap
import ph.para.shared.data.OfflineMapSource
import ph.para.shared.data.RefusedFileException
import ph.para.shared.model.MapLandmark
import kotlin.time.Duration.Companion.seconds

private val ASKS_AGAIN_AFTER = 10.seconds

/** Holds what is drawn under the routes, and the landmarks named on it, once each has come. */
class BasemapViewModel(
    private val source: BasemapSource,
    private val offline: OfflineMapSource,
    private val dressing: BasemapDressing,
    dispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {
    // Kept apart from the flow, which starts over each time the app comes back to the screen: a
    // style that came is never asked for again, as another would draw the whole map anew.
    private var loaded: BasemapState.Ready? = null

    /** The offline map [loaded] is drawn from, or null for the server's. */
    private var loadedFrom: KeptOfflineMap? = null

    /** The offline map's whenever the phone holds one, with a signal too: it costs no data. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<BasemapState> =
        flow {
            offline.load()
            emitAll(offline.kept.transformLatest { drawFrom(it) })
        }.flowOn(dispatcher)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), BasemapState.Loading)

    /** None until they come. Asked for again as the style is, and the map draws without them. */
    val landmarks: StateFlow<List<MapLandmark>> =
        flow { askForLandmarks() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), emptyList())

    private suspend fun FlowCollector<BasemapState>.drawFrom(kept: KeptOfflineMap?) {
        // The monthly map waits for the next start, and doesn't redraw this one under a finger. The
        // files of the one before it stay until then.
        val isOnlyNewer = kept != null && loadedFrom != null
        if (kept != loadedFrom && !isOnlyNewer) {
            loaded = null
            loadedFrom = kept
        }
        loaded?.let { emit(it) } ?: askUntilItComes(kept)
    }

    private suspend fun FlowCollector<BasemapState>.askUntilItComes(kept: KeptOfflineMap?) {
        while (loaded == null) {
            val wait =
                try {
                    val ready = ask(kept)
                    loaded = ready
                    emit(ready)
                    return
                } catch (none: FileUnavailableException) {
                    none.askAgainIn
                } catch (_: RefusedFileException) {
                    null
                }
            emit(BasemapState.Missing)
            delay(wait ?: ASKS_AGAIN_AFTER)
        }
    }

    private suspend fun ask(kept: KeptOfflineMap?): BasemapState.Ready {
        // Every one of the website's layers that the served style had, it had from this one.
        val served = kept?.let(::servedFrom) ?: source.style(BasemapStyle.Positron)
        val style = dressed(served, dressing.layers()).toString()
        return BasemapState.Ready(Basemap(style, dressing.pictures()))
    }

    private suspend fun FlowCollector<List<MapLandmark>>.askForLandmarks() {
        while (landmarks.value.isEmpty()) {
            try {
                emit(source.landmarks())
            } catch (none: FileUnavailableException) {
                delay(none.askAgainIn ?: ASKS_AGAIN_AFTER)
            } catch (_: RefusedFileException) {
                // Another shape: asking again can't help.
                return
            }
        }
    }
}
