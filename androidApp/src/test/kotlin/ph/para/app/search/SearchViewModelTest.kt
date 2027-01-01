package ph.para.app.search

import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import ph.para.app.direction
import ph.para.shared.domain.ModePick
import ph.para.shared.model.Line
import ph.para.shared.model.LngLat
import ph.para.shared.model.PublishedMap
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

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

    @BeforeTest
    fun useTheTestsClock() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun putMainBack() = Dispatchers.resetMain()

    @Test
    fun aRouteIsFoundOnceWithBothWaysAndTheFilterLeavesItOut() =
        runTest(dispatcher) {
            val viewModel = SearchViewModel(SavedStateHandle(), dispatcher)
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
        SearchViewModel(savedState, dispatcher).run {
            open()
            type("quiapo")
        }
        val again = SearchViewModel(savedState, dispatcher)
        assertEquals("quiapo", again.typed.value)
        again.close()
        assertEquals("", again.typed.value)
        assertFalse(again.isOpen.value)
    }
}
