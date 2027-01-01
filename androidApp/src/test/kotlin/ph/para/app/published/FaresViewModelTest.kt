package ph.para.app.published

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockEngineConfig
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import ph.para.app.MemoryStore
import ph.para.shared.data.FareSource
import ph.para.shared.domain.PricedRide
import ph.para.shared.domain.RideFare
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** A jeep's fare is ₱14, and ₱15 from 1 February in Manila. */
private const val FILE =
    """{"schema":1,"free":[],"by_station":[],"by_distance":[{"mode":"jeepney","rules":[
    {"from":"2026-01-01","minimum":1400,"minimum_km":4,"per_km":200,"discount_percent":20,
    "round_to":25,"source":"Made up"},{"from":"2027-02-01","minimum":1500,"minimum_km":4,
    "per_km":200,"discount_percent":20,"round_to":25,"source":"Made up"}]}]}"""

@OptIn(ExperimentalCoroutinesApi::class)
class FaresViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private var now = Instant.parse("2027-01-31T15:59:30Z")
    private var site = FILE
    private var isRefusing = false
    private var asked = 0
    private val clock =
        object : Clock {
            override fun now() = this@FaresViewModelTest.now
        }

    @BeforeTest
    fun useTheTestsClock() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun putMainBack() = Dispatchers.resetMain()

    private fun TestScope.viewModel(): FaresViewModel {
        val config =
            MockEngineConfig().apply {
                dispatcher = this@FaresViewModelTest.dispatcher
                addHandler {
                    asked++
                    if (isRefusing) return@addHandler respond("", HttpStatusCode.TooManyRequests)
                    respond(site)
                }
            }
        val client = HttpClient(MockEngine(config))
        val source =
            FareSource(
                client,
                MemoryStore(),
                shipped = { FILE },
                dispatcher,
                dispatcher.scheduler.timeSource,
            )
        val viewModel = FaresViewModel(source, clock)
        backgroundScope.launch { viewModel.today.collect {} }
        return viewModel
    }

    private fun jeepToday(viewModel: FaresViewModel): String? {
        val (fares, date) = viewModel.today.value ?: return null
        val ride = PricedRide("jeepney", null, 900.0, null, null, date)
        return (fares.of(ride) as? RideFare.Pesos)?.fare?.regular
    }

    @Test
    fun aFareThatWaitedForItsDayBeginsAtManilasMidnight() =
        runTest(dispatcher) {
            val viewModel = viewModel()
            viewModel.refresh()
            runCurrent()
            assertEquals("₱14", jeepToday(viewModel))
            now += 1.minutes
            testScheduler.advanceTimeBy(1.minutes)
            runCurrent()
            assertEquals("₱15", jeepToday(viewModel))
        }

    @Test
    fun refusedFaresKeepTheCopyAndThenComeByThemselves() =
        runTest(dispatcher) {
            isRefusing = true
            site = FILE.replace("1400", "1600")
            val viewModel = viewModel()
            viewModel.refresh()
            testScheduler.advanceTimeBy(50.seconds)
            assertEquals("₱14", jeepToday(viewModel))
            assertEquals(1, asked)
            isRefusing = false
            testScheduler.advanceTimeBy(30.seconds)
            assertEquals("₱16", jeepToday(viewModel))
            assertEquals(2, asked)
        }
}
