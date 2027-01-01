package ph.para.shared.data

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockEngineConfig
import io.ktor.client.engine.mock.respond
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private const val INDEX = PublishedMapAddresses.INDEX_URL
private const val MAP =
    """{"schema":6,"published_at":"new","variants":[],"stops":[],"links":[]}"""

@OptIn(ExperimentalCoroutinesApi::class) // For the test's clock.
class RefusalsTest {
    private var asked = 0
    private var isRefusing = true

    private fun TestScope.sourceOf(
        store: MapFileStore,
        retryAfter: String? = null,
    ): PublishedMapSource {
        val clock = StandardTestDispatcher(testScheduler)
        val headers = retryAfter?.let { headersOf(HttpHeaders.RetryAfter, it) } ?: Headers.Empty
        val config =
            MockEngineConfig().apply {
                dispatcher = clock
                addHandler {
                    asked++
                    if (isRefusing) {
                        respond("Too many", HttpStatusCode.TooManyRequests, headers)
                    } else {
                        respond(MAP)
                    }
                }
            }
        val client = HttpClient(MockEngine(config))
        return PublishedMapSource(client, store, clock, testTimeSource)
    }

    private fun assertWithin(
        from: Duration,
        to: Duration,
        wait: Duration?,
    ) = assertContains(from..to, assertNotNull(wait))

    @Test
    fun theWaitIsTheAnswersOrAMinuteAndUpToFifteenSecondsMore() {
        repeat(200) {
            assertWithin(20.seconds, 35.seconds, waitAfterRefusal("20"))
            for (unread in listOf(null, "", "soon", "0", "-5", "Fri, 01 Jan 2027 00:00:00 GMT")) {
                assertWithin(60.seconds, 75.seconds, waitAfterRefusal(unread))
            }
            assertWithin(5.minutes, 5.minutes + 15.seconds, waitAfterRefusal("86400"))
        }
        val waits = List(20) { waitAfterRefusal("60", Random(it)) }
        assertEquals(20, waits.toSet().size, "Phones refused together come back together")
    }

    @Test
    fun aRefusalIsNeverKeptAndTheCopyIsShown() =
        runTest {
            val kept = KeptFile(MAP.replace("new", "old"), "\"old\"")
            val store = MemoryFileStore(INDEX to kept)
            val seen = sourceOf(store).map().toList()
            assertEquals(
                listOf(Freshness.Checking, Freshness.NotRefreshed),
                seen.map { it.freshness },
            )
            assertEquals(kept, store.files[INDEX])
        }

    @Test
    fun theFileIsNotAskedForAgainUntilTheWaitIsOver() =
        runTest {
            val source = sourceOf(MemoryFileStore(), retryAfter = "30")
            val refused = assertFailsWith<FileUnavailableException> { source.map().toList() }
            assertWithin(30.seconds, 45.seconds, refused.askAgainIn)

            delay(29.seconds)
            isRefusing = false
            assertFailsWith<FileUnavailableException> { source.map().toList() }
            assertEquals(1, asked)

            delay(1.minutes)
            // The wait is over, and the map is still to be asked for.
            assertEquals(Duration.ZERO, source.mapRefusedFor())
            assertEquals(listOf(Freshness.Fresh), source.map().toList().map { it.freshness })
            assertNull(source.mapRefusedFor())
        }

    @Test
    fun refusedAgainItWaitsAgain() =
        runTest {
            val source = sourceOf(MemoryFileStore())
            repeat(3) { times ->
                assertFailsWith<FileUnavailableException> { source.map().toList() }
                assertEquals(times + 1, asked)
                assertWithin(60.seconds, 75.seconds, source.mapRefusedFor())
                delay(assertNotNull(source.mapRefusedFor()))
            }
        }

    @Test
    fun oneRefusedFileHoldsUpNoOther() =
        runTest {
            val source = sourceOf(MemoryFileStore())
            assertFailsWith<FileUnavailableException> { source.map().toList() }
            assertFailsWith<FileUnavailableException> { source.lineFile("v1") }
            assertEquals(2, asked)
        }

    @Test
    fun anAnswerToAnEarlierAskingDoesNotLiftALaterRefusal() =
        runTest {
            val refusals = Refusals(testTimeSource)
            refusals.add("map", retryAfter = null)
            val before = refusals.of("map")
            delay(1.seconds)
            refusals.add("map", retryAfter = null)
            refusals.remove("map", before)
            assertNotNull(refusals.waitFor("map"))
            refusals.remove("map", refusals.of("map"))
            assertNull(refusals.waitFor("map"))
        }
}
