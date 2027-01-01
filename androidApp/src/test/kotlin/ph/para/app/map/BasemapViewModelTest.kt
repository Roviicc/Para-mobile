package ph.para.app.map

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockEngineConfig
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.JsonArray
import ph.para.app.MemoryStore
import ph.para.shared.data.BasemapSource
import java.io.IOException
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertSame
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class BasemapViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private var isOnline = true
    private var isRefusing = false
    private val asked = mutableListOf<String>()

    private object NoPictures : BasemapDressing {
        override fun layers() = JsonArray(emptyList())

        override fun pictures() = emptyMap<String, Nothing>()
    }

    /** The offline map the phone holds. */
    private val offline = MemoryOfflineMaps(dispatcher)

    private fun viewModel(): BasemapViewModel {
        val engine =
            MockEngineConfig().apply {
                dispatcher = this@BasemapViewModelTest.dispatcher
                addHandler { request ->
                    asked += request.url.segments.last()
                    if (!isOnline) throw IOException("No network")
                    if (isRefusing) return@addHandler respond("", HttpStatusCode.TooManyRequests)
                    respond(
                        """{"schema":1,"sources":{},"layers":[],
                          "landmarks":[["w1","mall",121,14,11,40,"Mega"]]}""",
                    )
                }
            }
        val source =
            BasemapSource(
                HttpClient(MockEngine(engine)),
                MemoryStore(),
                dispatcher,
                dispatcher.scheduler.timeSource,
            )
        return BasemapViewModel(source, offline.source, NoPictures, dispatcher)
    }

    private fun TestScope.show(state: StateFlow<*>) = backgroundScope.launch { state.collect {} }

    @BeforeTest
    fun useTheTestsClock() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun putMainBack() = Dispatchers.resetMain()

    @Test
    fun aMapOpenedWithNoNetworkComesOnceThereIsOne() =
        runTest(dispatcher) {
            isOnline = false
            val viewModel = viewModel()
            show(viewModel.state)
            show(viewModel.landmarks)
            advanceTimeBy(1.seconds)
            assertEquals(BasemapState.Missing, viewModel.state.value)
            isOnline = true
            advanceTimeBy(10.seconds)
            assertIs<BasemapState.Ready>(viewModel.state.value)
            assertEquals(listOf("Mega"), viewModel.landmarks.value.map { it.name })
        }

    @Test
    fun aStyleThatCameIsNotAskedForAgain() =
        runTest(dispatcher) {
            val viewModel = viewModel()
            val first = show(viewModel.state)
            advanceTimeBy(1.seconds)
            first.cancel()
            advanceTimeBy(1.seconds)
            show(viewModel.state)
            advanceTimeBy(1.seconds)
            assertIs<BasemapState.Ready>(viewModel.state.value)
            assertEquals(listOf("positron"), asked)
        }

    @Test
    fun aRefusedMapWaitsTheServersTimeAndThenComes() =
        runTest(dispatcher) {
            isRefusing = true
            val viewModel = viewModel()
            show(viewModel.state)
            show(viewModel.landmarks)
            advanceTimeBy(50.seconds)
            assertEquals(BasemapState.Missing, viewModel.state.value)
            assertEquals(2, asked.size)
            isRefusing = false
            advanceTimeBy(30.seconds)
            assertIs<BasemapState.Ready>(viewModel.state.value)
            assertEquals(listOf("Mega"), viewModel.landmarks.value.map { it.name })
            assertEquals(4, asked.size)
        }

    @Test
    fun theOfflineMapIsDrawnWithNoNetworkAndNothingIsAskedFor() =
        runTest(dispatcher) {
            isOnline = false
            offline.keep("first")
            val viewModel = viewModel()
            show(viewModel.state)
            advanceTimeBy(1.seconds)
            val ready = assertIs<BasemapState.Ready>(viewModel.state.value)
            assertContains(ready.basemap.style, "pmtiles://file:///offline/first/tiles.pmtiles")
            assertContains(
                ready.basemap.style,
                "file:///offline/first/letters/{fontstack}/{range}.pbf",
            )
            assertEquals(emptyList(), asked)
        }

    @Test
    fun comingBackToTheOfflineMapDrawsNothingAnew() =
        runTest(dispatcher) {
            offline.keep("first")
            val viewModel = viewModel()
            val screen = show(viewModel.state)
            advanceTimeBy(1.seconds)
            val first = viewModel.state.value
            screen.cancel()
            advanceTimeBy(1.seconds)
            show(viewModel.state)
            advanceTimeBy(1.seconds)
            assertSame(first, viewModel.state.value)
        }

    @Test
    fun aNewerMapIsTakenUpOnlyAtTheNextStart() =
        runTest(dispatcher) {
            offline.keep("first")
            val viewModel = viewModel()
            show(viewModel.state)
            advanceTimeBy(1.seconds)
            val first = viewModel.state.value
            offline.offer =
                """{"schema":1,"file":"second.pmtiles","bytes":1,"sha256":"${"0".repeat(64)}",
                "built_at":"2027-01-18T12:00:00Z"}"""
            offline.hasAllTiles = true
            offline.source.download {}
            advanceTimeBy(1.seconds)
            assertEquals(
                "/offline/second",
                offline.source.kept.value
                    ?.folder,
            )
            assertSame(first, viewModel.state.value)
        }

    @Test
    fun aMapThatIsRemovedGivesWayToTheServers() =
        runTest(dispatcher) {
            offline.keep("first")
            val viewModel = viewModel()
            show(viewModel.state)
            advanceTimeBy(1.seconds)
            offline.source.remove()
            advanceTimeBy(1.seconds)
            val ready = assertIs<BasemapState.Ready>(viewModel.state.value)
            assertFalse("pmtiles" in ready.basemap.style)
            assertEquals(listOf("positron"), asked)
        }
}
