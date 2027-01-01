package ph.para.app.map

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import ph.para.shared.data.BasemapSource
import ph.para.shared.data.BasemapStyle
import ph.para.shared.data.FileUnavailableException
import ph.para.shared.data.RefusedFileException
import ph.para.shared.model.MapLandmark
import kotlin.time.Duration.Companion.seconds

private val ASKS_AGAIN_AFTER = 10.seconds

/** Holds what is drawn under the routes, and the landmarks named on it, once each has come. */
class BasemapViewModel(
    private val source: BasemapSource,
    private val assets: BasemapAssets,
    dispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {
    // Kept apart from the flow, which starts over each time the app comes back to the screen: a
    // style that came is never asked for again, as another would draw the whole map anew.
    private var loaded: BasemapState.Ready? = null

    val state: StateFlow<BasemapState> =
        flow { loaded?.let { emit(it) } ?: askUntilItComes() }
            .flowOn(dispatcher)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), BasemapState.Loading)

    /** None until they come, and none when they don't: the map only names fewer places. */
    val landmarks: StateFlow<List<MapLandmark>> =
        flow { emit(readLandmarks()) }
            .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    private suspend fun FlowCollector<BasemapState>.askUntilItComes() {
        while (loaded == null) {
            val ready = ask()
            loaded = ready
            emit(ready ?: BasemapState.Missing)
            if (ready == null) delay(ASKS_AGAIN_AFTER)
        }
    }

    private suspend fun ask(): BasemapState.Ready? =
        try {
            // Every one of the website's layers that the served style had, it had from this one.
            val served = source.style(BasemapStyle.Positron)
            val style = dressed(served, assets.layers()).toString()
            BasemapState.Ready(Basemap(style, assets.pictures()))
        } catch (_: FileUnavailableException) {
            null
        } catch (_: RefusedFileException) {
            null
        }

    private suspend fun readLandmarks(): List<MapLandmark> =
        try {
            source.landmarks()
        } catch (_: FileUnavailableException) {
            emptyList()
        } catch (_: RefusedFileException) {
            emptyList()
        }
}
