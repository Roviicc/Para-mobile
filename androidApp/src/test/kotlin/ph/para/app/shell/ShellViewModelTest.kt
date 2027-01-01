package ph.para.app.shell

import androidx.lifecycle.SavedStateHandle
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockEngineConfig
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import ph.para.app.MemoryStore
import ph.para.app.direction
import ph.para.app.usage.TripWatch
import ph.para.shared.data.PublishedMapSource
import ph.para.shared.model.Line
import ph.para.shared.model.LineFile
import ph.para.shared.model.LngLat
import java.io.IOException
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class ShellViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private var isOnline = true
    private var isRefusing = false
    private var asked = 0
    private val slow = mutableSetOf<String>()

    @BeforeTest
    fun useTheTestsClock() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun putMainBack() = Dispatchers.resetMain()

    /** A site where each direction's line starts at its own number of degrees. */
    private fun viewModel(savedState: SavedStateHandle = SavedStateHandle()): ShellViewModel {
        val engine =
            MockEngineConfig().apply {
                dispatcher = this@ShellViewModelTest.dispatcher
                addHandler { request ->
                    asked++
                    if (!isOnline) throw IOException("No network")
                    if (isRefusing) return@addHandler respond("", HttpStatusCode.TooManyRequests)
                    val id =
                        request.url.segments
                            .last()
                            .removeSuffix(".json")
                    if (id in slow) delay(5.seconds)
                    respond(
                        """{"schema":2,"id":"$id",""" +
                            """"shape":{"type":"LineString","coordinates":[[$id,14],[121,15]]}}""",
                    )
                }
            }
        val source =
            PublishedMapSource(
                HttpClient(MockEngine(engine)),
                MemoryStore(),
                dispatcher,
                dispatcher.scheduler.timeSource,
            )
        // What it tells of trips is TripWatchTest's.
        val trips = TripWatch({}, CoroutineScope(dispatcher), MutableStateFlow(true))
        return ShellViewModel(savedState, source, trips)
    }

    private fun lineFrom(lng: Double) =
        LineState.Ready(
            "${lng.toInt()}",
            LineFile(Line(listOf(LngLat(lng, 14.0), LngLat(121.0, 15.0))), pass = null),
        )

    private fun test(block: suspend TestScope.() -> Unit) = runTest(dispatcher) { block() }

    /** Listens to the line as the screen does. */
    private fun TestScope.show(viewModel: ShellViewModel) {
        backgroundScope.launch { viewModel.line.collect {} }
        advanceUntilIdle()
    }

    @Test
    fun theAppOpensAtTheRoutes() =
        test {
            assertEquals(Destination.Routes, viewModel().destination.value)
        }

    @Test
    fun backGoesTheWayTheCommuterCame() =
        test {
            val viewModel = viewModel()
            viewModel.open(Destination.Route("120"))
            viewModel.open(Destination.Route("119"))
            advanceUntilIdle()
            assertEquals(Destination.Route("119"), viewModel.destination.value)
            viewModel.back()
            advanceUntilIdle()
            assertEquals(Destination.Route("120"), viewModel.destination.value)
            viewModel.back()
            viewModel.back()
            advanceUntilIdle()
            assertEquals(Destination.Routes, viewModel.destination.value)
        }

    @Test
    fun whatIsBehindIsWhereBackGoes() =
        test {
            val viewModel = viewModel()
            runCurrent()
            assertEquals(null, viewModel.behind.value)
            val list = Destination.RoutesHere(listOf("120", "121"))
            viewModel.open(list)
            runCurrent()
            assertEquals(Destination.Routes, viewModel.behind.value)
            viewModel.open(Destination.Route("120"))
            runCurrent()
            val behind = viewModel.behind.value
            assertEquals(list, behind)
            viewModel.back()
            runCurrent()
            assertEquals(behind, viewModel.destination.value)
        }

    @Test
    fun whatWasOpenIsOpenAgainAfterAndroidClosedTheApp() =
        test {
            val savedState = SavedStateHandle()
            viewModel(savedState).open(Destination.Route("120"))
            assertEquals(Destination.Route("120"), viewModel(savedState).destination.value)
        }

    @Test
    fun savedStateOfAnotherVersionOpensAtTheRoutes() =
        test {
            val savedState = SavedStateHandle(mapOf("opened" to """[{"type":"gone"}]"""))
            assertEquals(Destination.Routes, viewModel(savedState).destination.value)
        }

    @Test
    fun theLineIsTheOpenRoutes() =
        test {
            val viewModel = viewModel()
            show(viewModel)
            assertEquals(LineState.Loading, viewModel.line.value)
            viewModel.open(Destination.Route("120"))
            advanceUntilIdle()
            assertEquals(lineFrom(120.0), viewModel.line.value)
            viewModel.open(Destination.Route("119"))
            advanceUntilIdle()
            assertEquals(lineFrom(119.0), viewModel.line.value)
            viewModel.back()
            viewModel.back()
            advanceUntilIdle()
            assertEquals(LineState.Loading, viewModel.line.value)
        }

    @Test
    fun aSlowLineOfARouteLeftBehindNeverShows() =
        test {
            slow += "120"
            val viewModel = viewModel()
            val seen = mutableListOf<LineState>()
            backgroundScope.launch { viewModel.line.collect { seen += it } }
            viewModel.open(Destination.Route("120"))
            runCurrent()
            viewModel.open(Destination.Route("119"))
            advanceTimeBy(10.seconds)
            assertEquals(lineFrom(119.0), viewModel.line.value)
            assertFalse(lineFrom(120.0) in seen)
        }

    @Test
    fun aRouteTappedTwiceIsClosedOnce() =
        test {
            val viewModel = viewModel()
            viewModel.open(Destination.Route("120"))
            viewModel.open(Destination.Route("120"))
            viewModel.back()
            advanceUntilIdle()
            assertEquals(Destination.Routes, viewModel.destination.value)
        }

    @Test
    fun aLineThatDidNotComeCanBeTriedAgain() =
        test {
            val viewModel = viewModel()
            show(viewModel)
            isOnline = false
            viewModel.open(Destination.Route("120"))
            advanceUntilIdle()
            assertEquals(LineState.Failed, viewModel.line.value)
            isOnline = true
            viewModel.retryLine()
            advanceUntilIdle()
            assertEquals(lineFrom(120.0), viewModel.line.value)
        }

    @Test
    fun aTapOnOneRouteOpensItAndOnSeveralListsThem() =
        test {
            val viewModel = viewModel()
            val one = direction("a", line = null)
            val other = one.copy(id = "b", routeId = "another")
            viewModel.openTapped(listOf(one))
            advanceUntilIdle()
            assertEquals(Destination.Route("a"), viewModel.destination.value)
            viewModel.openTapped(listOf(one, other))
            advanceUntilIdle()
            assertEquals(Destination.RoutesHere(listOf("a", "b")), viewModel.destination.value)
            viewModel.openTapped(emptyList())
            advanceUntilIdle()
            assertEquals(Destination.Routes, viewModel.destination.value)
        }

    @Test
    fun aTripTurnedRoundIsClosedToWhereItWasOpenedFrom() =
        test {
            val viewModel = viewModel()
            viewModel.open(Destination.Route("120"))
            viewModel.open(Destination.Route("119"))
            viewModel.turnTo(Destination.Route("118"))
            advanceUntilIdle()
            assertEquals(Destination.Route("118"), viewModel.destination.value)
            viewModel.back()
            advanceUntilIdle()
            assertEquals(Destination.Route("120"), viewModel.destination.value)
        }

    @Test
    fun aRefusedLineHasNotFailedAndComesByItself() =
        test {
            isRefusing = true
            val viewModel = viewModel()
            backgroundScope.launch { viewModel.line.collect {} }
            viewModel.open(Destination.Route("120"))
            advanceTimeBy(50.seconds)
            assertEquals(LineState.Loading, viewModel.line.value)
            assertEquals(1, asked)
            isRefusing = false
            advanceTimeBy(30.seconds)
            assertEquals(lineFrom(120.0), viewModel.line.value)
            assertEquals(2, asked)
        }

    @Test
    fun aRefusedLineIsNotAskedForOnceItsRouteIsClosed() =
        test {
            isRefusing = true
            val viewModel = viewModel()
            backgroundScope.launch { viewModel.line.collect {} }
            viewModel.open(Destination.Route("120"))
            advanceTimeBy(50.seconds)
            viewModel.back()
            advanceTimeBy(300.seconds)
            assertEquals(1, asked)
        }

    @Test
    fun aRefusedLineIsNotAskedForWhileTheAppIsAway() =
        test {
            isRefusing = true
            val viewModel = viewModel()
            val screen = backgroundScope.launch { viewModel.line.collect {} }
            viewModel.open(Destination.Route("120"))
            advanceTimeBy(50.seconds)
            screen.cancel()
            isRefusing = false
            advanceTimeBy(300.seconds)
            assertEquals(1, asked)
            show(viewModel)
            advanceTimeBy(5.seconds)
            assertEquals(2, asked)
            assertEquals(lineFrom(120.0), viewModel.line.value)
        }

    @Test
    fun aLineThatCameIsNotAskedForAgainWhenTheAppComesBack() =
        test {
            val viewModel = viewModel()
            viewModel.open(Destination.Route("120"))
            val screen = backgroundScope.launch { viewModel.line.collect {} }
            advanceUntilIdle()
            screen.cancel()
            advanceUntilIdle()
            show(viewModel)
            assertEquals(lineFrom(120.0), viewModel.line.value)
            assertEquals(1, asked)
        }
}
