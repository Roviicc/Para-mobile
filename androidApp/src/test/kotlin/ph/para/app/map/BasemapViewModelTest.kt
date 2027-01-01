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
import kotlin.test.assertEquals
import kotlin.test.assertIs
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
        return BasemapViewModel(source, NoPictures, dispatcher)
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
}
