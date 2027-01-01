package ph.para.shared.data

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.time.Instant

private const val INDEX = """{"schema":6,"published_at":"","variants":[],"stops":[],"links":[]}"""

/** What the sources tell of the servers' answers, for the usage counts. */
class ToldOfAnswersTest {
    private var refusals = 0
    private var silences = 0

    private val refusing: suspend MockRequestHandleScope.() -> HttpResponseData = {
        respond("", HttpStatusCode.TooManyRequests)
    }

    private fun clientOf(answer: suspend MockRequestHandleScope.() -> HttpResponseData) =
        HttpClient(MockEngine { answer() })

    private fun mapSource(answer: suspend MockRequestHandleScope.() -> HttpResponseData) =
        PublishedMapSource(
            clientOf(answer),
            MemoryFileStore(PublishedMapAddresses.INDEX_URL to KeptFile(INDEX, etag = null)),
            onRefused = { refusals++ },
            onUnanswered = { silences++ },
        )

    private fun fareSource() =
        FareSource(
            clientOf(refusing),
            MemoryFileStore(),
            shipped = { "" },
            onRefused = { refusals++ },
        )

    @Test
    fun onlyNoAnswerAtAllIsSilence() =
        runTest {
            mapSource { throw IOException("No network") }.map().collect()
            assertEquals(1, silences)
            mapSource { respond(INDEX) }.map().collect()
            mapSource { respond("", HttpStatusCode.InternalServerError) }.map().collect()
            mapSource { respond("<html>Sign in to this Wi-Fi</html>") }.map().collect()
            mapSource(refusing).map().collect()
            assertEquals(1, silences)
        }

    @Test
    fun silenceIsToldWithNoCopyKeptToo() =
        runTest {
            val source =
                PublishedMapSource(
                    clientOf { throw IOException("No network") },
                    MemoryFileStore(),
                    onUnanswered = { silences++ },
                )
            source.map().catch { }.collect()
            assertEquals(1, silences)
        }

    @Test
    fun aRefusalIsToldOnceAndNotForAnAskingThatWasNeverSent() =
        runTest {
            val source = mapSource(refusing)
            source.map().collect()
            source.map().collect()
            assertEquals(1, refusals)
            assertEquals(0, silences)
        }

    @Test
    fun everySourceTellsOfARefusal() =
        runTest {
            fareSource().fares().collect()
            val basemap =
                BasemapSource(clientOf(refusing), MemoryFileStore(), onRefused = { refusals++ })
            assertFailsWith<FileUnavailableException> { basemap.landmarks() }
            val offline =
                OfflineMapSource(
                    clientOf(refusing),
                    MemoryFileStore(),
                    MemoryOfflineMapStore(),
                    fontStacks = { emptySet() },
                    onRefused = { refusals++ },
                )
            assertFailsWith<FileUnavailableException> { offline.offered() }
            assertEquals(3, refusals)
        }

    @Test
    fun theDailyCheckTellsNothing() =
        runTest {
            mapSource(refusing).refreshCopy()
            mapSource { throw IOException("No network") }.refreshCopy()
            fareSource().refreshCopy()
            assertEquals(0, refusals)
            assertEquals(0, silences)
        }

    @Test
    fun theMapSaysWhenItWasLastConfirmed() =
        runTest {
            val at = Instant.parse("2027-02-01T00:00:00Z")
            val store =
                MemoryFileStore(PublishedMapAddresses.INDEX_URL to KeptFile(INDEX, null, at))
            val client = clientOf { respond(INDEX) }
            assertEquals(at, PublishedMapSource(client, store).confirmedAt())
            assertEquals(null, PublishedMapSource(client, MemoryFileStore()).confirmedAt())
        }
}
