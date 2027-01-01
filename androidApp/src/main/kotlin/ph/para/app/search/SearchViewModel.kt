package ph.para.app.search

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ph.para.app.usage.RESTED_AFTER
import ph.para.app.usage.SearchWatch
import ph.para.app.usage.isSearchable
import ph.para.shared.domain.MapSearch
import ph.para.shared.domain.ModePick
import ph.para.shared.domain.PlaceMatch
import ph.para.shared.domain.RouteMatch
import ph.para.shared.model.PublishedMap

private const val TYPED = "typed"
private const val IS_OPEN = "searching"

/** What was found for the words in [typed]. */
data class Results(
    val typed: String = "",
    val routes: List<RouteMatch> = emptyList(),
    val places: List<PlaceMatch> = emptyList(),
)

/** Holds the search: whether it is open, what is typed, and what that finds on the phone's map. */
@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModel(
    private val savedState: SavedStateHandle,
    private val watch: SearchWatch,
    dispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {
    private val map = MutableStateFlow<PublishedMap?>(null)
    private val picks = MutableStateFlow(emptySet<ModePick>())

    val isOpen: StateFlow<Boolean> = savedState.getStateFlow(IS_OPEN, false)
    val typed: StateFlow<String> = savedState.getStateFlow(TYPED, "")

    val results: StateFlow<Results> =
        combine(map.filterNotNull().map(::MapSearch), picks, typed, ::Triple)
            .mapLatest { (search, picks, typed) ->
                Results(typed, search.routes(typed, picks), search.places(typed))
            }.flowOn(dispatcher)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), Results())

    init {
        viewModelScope.launch {
            combine(isOpen, typed, ::Pair).collectLatest { (isOpen, typed) ->
                if (isOpen && isSearchable(typed)) tellOnceRested(typed)
            }
        }
    }

    /** With the filter on, that may be why nothing is found. */
    private suspend fun tellOnceRested(typed: String) {
        delay(RESTED_AFTER)
        val found = results.first { it.typed == typed }
        if (picks.value.isEmpty()) {
            watch.onRest(isFound = found.routes.isNotEmpty() || found.places.isNotEmpty())
        }
    }

    fun show(
        map: PublishedMap?,
        picks: Set<ModePick>,
    ) {
        this.map.value = map
        this.picks.value = picks
    }

    fun open() {
        watch.onOpenOrClose()
        savedState[IS_OPEN] = true
    }

    fun type(text: String) {
        savedState[TYPED] = text
    }

    /** A result is being opened. */
    fun pick() = watch.onPick()

    /** Cancel: what was typed goes with it. */
    fun close() {
        watch.onOpenOrClose()
        savedState[IS_OPEN] = false
        savedState[TYPED] = ""
    }
}
