package ph.para.app.search

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import ph.para.app.direction
import ph.para.app.usage.SearchWatch
import ph.para.shared.domain.ModePick
import ph.para.shared.model.Line
import ph.para.shared.model.LngLat
import ph.para.shared.model.PublishedMap
import ph.para.shared.model.SearchOutcome
import ph.para.shared.model.UsageEvent
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val line = Line(listOf(LngLat(121.0, 14.6), LngLat(121.1, 14.5)))
    private val map =
        PublishedMap(
            publishedAt = "",
            license = null,
            attribution = null,
            directions = listOf(direction("there", line), direction("back", line)),
            hotspots = emptyList(),
            links = emptyList(),
            skipped = 0,
        )

    private val events = mutableListOf<UsageEvent>()
    private val outcomes get() =
        events.filterIsInstance<UsageEvent.Searched>().map { it.outcome }

    private fun viewModel(savedState: SavedStateHandle = SavedStateHandle()) =
        SearchViewModel(savedState, SearchWatch(events::add), dispatcher)

    /** One whose search is open on the map. */
    private fun searching(picks: Set<ModePick> = emptySet()) =
        viewModel().apply {
            show(map, picks)
            open()
        }

    @BeforeTest
    fun useTheTestsClock() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun putMainBack() = Dispatchers.resetMain()

    @Test
    fun aRouteIsFoundOnceWithBothWaysAndTheFilterLeavesItOut() =
        runTest(dispatcher) {
            val viewModel = viewModel()
            backgroundScope.launch { viewModel.results.collect {} }
            viewModel.show(map, emptySet())
            viewModel.type("cubao")
            advanceUntilIdle()
            val found = viewModel.results.value.routes
            assertEquals(listOf("Cubao – Pasig" to 2), found.map { it.name to it.directions.size })
            viewModel.show(map, setOf(ModePick.Ferry))
            advanceUntilIdle()
            assertEquals(emptyList(), viewModel.results.value.routes)
        }

    @Test
    fun whatWasTypedComesBackAfterAndroidClosedTheAppAndCancelDropsIt() {
        val savedState = SavedStateHandle()
        viewModel(savedState).run {
            open()
            type("quiapo")
        }
        val again = viewModel(savedState)
        assertEquals("quiapo", again.typed.value)
        again.close()
        assertEquals("", again.typed.value)
        assertFalse(again.isOpen.value)
    }

    @Test
    fun wordsAreASearchOnceTheyRestForASecond() =
        runTest(dispatcher) {
            val viewModel = searching()
            viewModel.type("cub")
            advanceTimeBy(900.milliseconds)
            viewModel.type("cubao")
            advanceTimeBy(900.milliseconds)
            assertEquals(emptyList(), outcomes)
            advanceTimeBy(200.milliseconds)
            assertEquals(listOf(SearchOutcome.Found), outcomes)
            viewModel.type("zzz")
            advanceUntilIdle()
            assertEquals(SearchOutcome.Nothing, outcomes.last())
            viewModel.close()
            assertEquals(UsageEvent.SearchEnded, events.last())
            viewModel.viewModelScope.cancel()
        }

    @Test
    fun oneLetterOrAFilteredSearchOrOneClosedAtOnceIsNone() =
        runTest(dispatcher) {
            val short = searching()
            short.type(" c ")
            advanceUntilIdle()
            val filtered = searching(setOf(ModePick.Ferry))
            filtered.type("cubao")
            advanceUntilIdle()
            val hasty = searching()
            hasty.type("cubao")
            advanceTimeBy(900.milliseconds)
            hasty.close()
            advanceUntilIdle()
            assertEquals(emptyList(), outcomes)
            listOf(short, filtered, hasty).forEach { it.viewModelScope.cancel() }
        }

    @Test
    fun aPickCountsOnceTheWordsHaveRested() =
        runTest(dispatcher) {
            val viewModel = searching()
            viewModel.type("cubao")
            advanceTimeBy(500.milliseconds)
            viewModel.pick()
            assertEquals(emptyList(), outcomes)
            advanceUntilIdle()
            assertEquals(listOf(SearchOutcome.Picked), outcomes)
            viewModel.viewModelScope.cancel()
        }

    @Test
    fun aPickAfterTheyRestedIsToldAtOnceAndNotKeptForTheNextSearch() =
        runTest(dispatcher) {
            val viewModel = searching()
            viewModel.type("cubao")
            advanceUntilIdle()
            viewModel.pick()
            assertEquals(SearchOutcome.Picked, outcomes.last())
            viewModel.close()
            viewModel.open()
            viewModel.type("zzz")
            advanceUntilIdle()
            assertEquals(SearchOutcome.Nothing, outcomes.last())
            viewModel.viewModelScope.cancel()
        }
}
