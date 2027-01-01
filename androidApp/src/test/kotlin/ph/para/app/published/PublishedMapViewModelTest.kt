package ph.para.app.published

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockEngineConfig
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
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
import ph.para.shared.data.Freshness
import ph.para.shared.data.KeptFile
import ph.para.shared.data.MapFileStore
import ph.para.shared.data.PublishedMapAddresses
import ph.para.shared.data.PublishedMapSource
import java.io.IOException
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

private const val INDEX = PublishedMapAddresses.INDEX_URL

private val now = Instant.parse("2027-01-04T02:00:00Z")

private fun index(
    publishedAt: String,
    schema: Int = 6,
    hasRoute: Boolean = true,
): String {
    val route =
        """
        {"id":"d1","route_id":"r1","direction_name":null,"origin_terminal":null,
         "destination_terminal":null,"reversed":false,"confidence":"drawn",
         "overview":{"type":"LineString","coordinates":[[121.0,14.6],[121.1,14.5]]},"metres":9000,
         "route":{"id":"r1","signboard":null,"long_name":null,"mode":"jeepney","fare_note":null,
         "head_stop_id":"s1","tail_stop_id":"s2","via":null,"name":"Cubao – Pasig"}}
        """.trimIndent()
    val variants = if (hasRoute) route else ""
    return """{"schema":$schema,"published_at":"$publishedAt","variants":[$variants],""" +
        """"stops":[],"links":[]}"""
}

@OptIn(ExperimentalCoroutinesApi::class)
class PublishedMapViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val store = MemoryStore()

    /** What the site gives. Null is no network. */
    private var site: String? = null
    private var siteTakes = 1.seconds
    private var isRefusing = false
    private var asked = 0

    @BeforeTest
    fun useTheTestsClock() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun putMainBack() = Dispatchers.resetMain()

    private fun viewModel(store: MapFileStore = this.store): PublishedMapViewModel {
        val engine =
            MockEngineConfig().apply {
                dispatcher = this@PublishedMapViewModelTest.dispatcher
                addHandler {
                    asked++
                    delay(siteTakes)
                    if (isRefusing) return@addHandler respond("", HttpStatusCode.TooManyRequests)
                    respond(site ?: throw IOException("No network"), HttpStatusCode.OK)
                }
            }
        val source =
            PublishedMapSource(
                HttpClient(MockEngine(engine)),
                store,
                dispatcher,
                dispatcher.scheduler.timeSource,
            )
        val clock =
            object : Clock {
                override fun now() = now
            }
        return PublishedMapViewModel(source, clock)
    }

    private fun test(block: suspend TestScope.() -> Unit) = runTest(dispatcher) { block() }

    private fun PublishedMapViewModel.ready() = assertIs<MapState.Ready>(state.value)

    @Test
    fun itIsLoadingUntilTheFirstMapComes() =
        test {
            site = index("2027-01-01T01:00:00Z")
            val viewModel = viewModel()
            viewModel.refresh()
            runCurrent()
            assertEquals(MapState.Loading, viewModel.state.value)
            advanceUntilIdle()
            assertEquals(Freshness.Fresh, viewModel.ready().freshness)
            assertEquals(3, viewModel.ready().daysOld)
        }

    @Test
    fun theKeptMapIsThereBeforeTheSiteAnswers() =
        test {
            store.files[INDEX] = KeptFile(index("2026-12-30T01:00:00Z"), etag = null)
            site = index("2027-01-04T01:00:00Z")
            val viewModel = viewModel()
            viewModel.refresh()
            runCurrent()
            assertEquals(Freshness.Checking, viewModel.ready().freshness)
            assertEquals(5, viewModel.ready().daysOld)
            advanceUntilIdle()
            assertEquals(Freshness.Fresh, viewModel.ready().freshness)
            assertEquals(0, viewModel.ready().daysOld)
        }

    @Test
    fun withNoNetworkTheKeptMapStaysAndSaysSo() =
        test {
            store.files[INDEX] = KeptFile(index("2026-12-30T01:00:00Z"), etag = null)
            val viewModel = viewModel()
            viewModel.refresh()
            advanceUntilIdle()
            assertEquals(Freshness.NotRefreshed, viewModel.ready().freshness)
            assertEquals(5, viewModel.ready().daysOld)
        }

    @Test
    fun withNoNetworkAndNoCopyItFailsAndCanBeTriedAgain() =
        test {
            val viewModel = viewModel()
            viewModel.refresh()
            advanceUntilIdle()
            assertEquals(MapState.Failed(MapFailure.Unavailable), viewModel.state.value)

            site = index("2027-01-01T01:00:00Z")
            viewModel.refresh()
            assertEquals(MapState.Loading, viewModel.state.value)
            advanceUntilIdle()
            assertEquals(Freshness.Fresh, viewModel.ready().freshness)
        }

    @Test
    fun aFullPhoneStillHasTheMapItIsShowingWhenTheNetworkGoes() =
        test {
            site = index("2027-01-01T01:00:00Z")
            val viewModel = viewModel(MemoryStore(isFull = true))
            viewModel.refresh()
            advanceUntilIdle()

            site = null
            viewModel.refresh()
            advanceUntilIdle()
            assertEquals(Freshness.NotRefreshed, viewModel.ready().freshness)
        }

    @Test
    fun aFullPhoneDoesNotGoBackToTheOlderCopyItKept() =
        test {
            val older = KeptFile(index("2026-12-01T01:00:00Z"), etag = null)
            site = index("2027-01-01T01:00:00Z")
            val viewModel = viewModel(MemoryStore(mutableMapOf(INDEX to older), isFull = true))
            viewModel.refresh()
            advanceUntilIdle()
            assertEquals(3, viewModel.ready().daysOld)

            site = null
            viewModel.refresh()
            advanceUntilIdle()
            assertEquals(3, viewModel.ready().daysOld)
            assertEquals(Freshness.NotRefreshed, viewModel.ready().freshness)
        }

    @Test
    fun tryingAgainDoesNotWaitForASlowAnswer() =
        test {
            store.files[INDEX] = KeptFile(index("2026-12-30T01:00:00Z"), etag = null)
            site = index("2027-01-04T01:00:00Z")
            siteTakes = 60.seconds
            val viewModel = viewModel()
            viewModel.refresh()
            advanceTimeBy(4.seconds)
            assertEquals(Freshness.NotRefreshed, viewModel.ready().freshness)

            siteTakes = 1.seconds
            viewModel.tryAgain()
            runCurrent()
            assertEquals(Freshness.Checking, viewModel.ready().freshness)
            advanceTimeBy(2.seconds)
            assertEquals(Freshness.Fresh, viewModel.ready().freshness)
        }

    @Test
    fun aMapForANewerAppIsSaidAsItIsWhateverIsKept() =
        test {
            store.files[INDEX] = KeptFile(index("2026-12-30T01:00:00Z"), etag = null)
            site = index("2027-01-04T01:00:00Z", schema = 7)
            val viewModel = viewModel()
            viewModel.refresh()
            advanceUntilIdle()
            assertEquals(MapState.Failed(MapFailure.TooNew), viewModel.state.value)
        }

    @Test
    fun aFileThatIsNoMapCannotBeRead() =
        test {
            site = """{"schema":6}"""
            val viewModel = viewModel()
            viewModel.refresh()
            advanceUntilIdle()
            assertEquals(MapState.Failed(MapFailure.Unreadable), viewModel.state.value)
        }

    @Test
    fun aMapWithNoRoutesIsEmpty() =
        test {
            site = index("2027-01-04T01:00:00Z", hasRoute = false)
            val viewModel = viewModel()
            viewModel.refresh()
            advanceUntilIdle()
            assertEquals(MapState.Empty, viewModel.state.value)
        }

    @Test
    fun refusedWithNothingKeptItSaysSoAndComesByItself() =
        test {
            site = index("2027-01-04T01:00:00Z")
            isRefusing = true
            val viewModel = viewModel()
            viewModel.refresh()
            advanceTimeBy(2.seconds)
            assertEquals(MapState.Failed(MapFailure.Busy), viewModel.state.value)

            // A commuter who comes back or tries again sends nothing sooner.
            isRefusing = false
            viewModel.refresh()
            viewModel.tryAgain()
            advanceTimeBy(50.seconds)
            assertEquals(1, asked)
            assertEquals(MapState.Failed(MapFailure.Busy), viewModel.state.value)

            advanceTimeBy(30.seconds)
            assertEquals(2, asked)
            assertEquals(Freshness.Fresh, viewModel.ready().freshness)
        }

    @Test
    fun refusedWithACopyItKeepsShowingItAndRefreshesByItself() =
        test {
            store.files[INDEX] = KeptFile(index("2026-12-30T01:00:00Z"), etag = null)
            site = index("2027-01-04T01:00:00Z")
            isRefusing = true
            val viewModel = viewModel()
            viewModel.refresh()
            advanceTimeBy(2.seconds)
            assertEquals(5, viewModel.ready().daysOld)
            isRefusing = false
            advanceTimeBy(80.seconds)
            assertEquals(0, viewModel.ready().daysOld)
        }

    @Test
    fun aRefusedPhoneAsksForNobodyWhileTheAppIsAway() =
        test {
            site = index("2027-01-04T01:00:00Z")
            isRefusing = true
            val viewModel = viewModel()
            viewModel.refresh()
            advanceTimeBy(2.seconds)
            viewModel.leave()
            isRefusing = false
            advanceTimeBy(600.seconds)
            assertEquals(1, asked)
            viewModel.refresh()
            advanceTimeBy(2.seconds)
            assertEquals(2, asked)
            assertEquals(Freshness.Fresh, viewModel.ready().freshness)
        }

    @Test
    fun aCopyNobodyCouldCheckForTwoWeeksIsTooOld() =
        test {
            val old = index("2026-11-01T01:00:00Z")
            store.files[INDEX] = KeptFile(old, etag = null, checkedAt = now - 15.days)
            val viewModel = viewModel()
            backgroundScope.launch { viewModel.isTooOld.collect {} }
            viewModel.refresh()
            runCurrent()
            // Not while the site is still being asked.
            assertEquals(Freshness.Checking, viewModel.ready().freshness)
            assertEquals(false, viewModel.isTooOld.value)
            advanceTimeBy(5.seconds)
            assertEquals(true, viewModel.isTooOld.value)

            // Closed, it stays so until the commuter comes back.
            viewModel.closeWarning()
            runCurrent()
            assertEquals(false, viewModel.isTooOld.value)
            viewModel.leave()
            viewModel.refresh()
            advanceTimeBy(5.seconds)
            assertEquals(true, viewModel.isTooOld.value)

            // Once the site says it is still the newest, it is as good as new.
            site = old
            viewModel.refresh()
            advanceTimeBy(5.seconds)
            assertEquals(false, viewModel.isTooOld.value)
            site = null
            viewModel.refresh()
            advanceTimeBy(5.seconds)
            assertEquals(false, viewModel.isTooOld.value)
        }

    @Test
    fun aNewerCopyKeptByTheDailyCheckTakesTheShownOnesPlace() =
        test {
            site = index("2027-01-01T01:00:00Z")
            val viewModel = viewModel()
            viewModel.refresh()
            advanceUntilIdle()
            store.files[INDEX] = KeptFile(index("2027-01-03T01:00:00Z"), etag = null)
            site = null
            viewModel.refresh()
            advanceUntilIdle()
            assertEquals(1, viewModel.ready().daysOld)
        }
}
