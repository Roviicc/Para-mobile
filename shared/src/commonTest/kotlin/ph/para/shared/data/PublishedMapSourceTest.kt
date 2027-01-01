package ph.para.shared.data

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockEngineConfig
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondRedirect
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import ph.para.shared.model.LineFile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

private typealias Site = suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData

private const val INDEX = PublishedMapAddresses.INDEX_URL
private const val PAGE = "<!doctype html><html><body>Para</body></html>"

class PublishedMapSourceTest {
    private class MemoryStore(
        val files: MutableMap<String, KeptFile> = mutableMapOf(),
        val failure: Exception? = null,
        val writeTakes: Duration = Duration.ZERO,
    ) : MapFileStore {
        val checked = mutableListOf<String>()

        override suspend fun read(url: String): KeptFile? {
            failure?.let { throw it }
            return files[url]
        }

        override suspend fun write(
            url: String,
            file: KeptFile,
        ) {
            failure?.let { throw it }
            delay(writeTakes)
            files[url] = file
        }

        override suspend fun markChecked(url: String) {
            failure?.let { throw it }
            checked += url
        }
    }

    private val asked = mutableListOf<HttpRequestData>()

    private fun TestScope.sourceOf(
        store: MapFileStore,
        site: Site,
    ): PublishedMapSource {
        // The site's answers wait on the test's own clock.
        val clock = StandardTestDispatcher(testScheduler)
        val config =
            MockEngineConfig().apply {
                dispatcher = clock
                addHandler { request ->
                    asked += request
                    site(request)
                }
            }
        return PublishedMapSource(HttpClient(MockEngine(config)), store, clock)
    }

    private fun index(publishedAt: String): String =
        """{"schema":6,"published_at":"$publishedAt","variants":[],"stops":[],"links":[]}"""

    private fun MockRequestHandleScope.file(
        text: String,
        etag: String = "W/\"new\"",
    ) = respond(text, HttpStatusCode.OK, headersOf(HttpHeaders.ETag, etag))

    private fun storeWith(text: String) =
        MemoryStore(mutableMapOf(INDEX to KeptFile(text, etag = "W/\"old\"")))

    /** What a map's screen is given: when each was published, and how new it is. */
    private suspend fun PublishedMapSource.seen(): List<Pair<String, Freshness>> =
        map().toList().map { it.map.publishedAt to it.freshness }

    private val anyFailure: Map<String, Site> =
        mapOf(
            "no network" to { _ -> throw IOException("No network") },
            "a server's error" to { _ -> respond("{}", HttpStatusCode.InternalServerError) },
            "a page in place of the file" to { _ -> respond(PAGE) },
            "a redirect that never ends" to { request ->
                respondRedirect(request.url.toString())
            },
            "an error of the engine's own" to { _ -> throw IllegalStateException("Engine") },
            "a file cut short" to { _ -> respond(index("new").dropLast(4)) },
        )

    @Test
    fun theFirstMapIsKeptWithItsETag() =
        runTest {
            val store = MemoryStore()
            val source = sourceOf(store) { file(index("new")) }
            assertEquals(listOf("new" to Freshness.Fresh), source.seen())
            assertEquals(KeptFile(index("new"), "W/\"new\""), store.files[INDEX])
            assertNull(asked.single().headers[HttpHeaders.IfNoneMatch])
            assertEquals(INDEX, asked.single().url.toString())
        }

    @Test
    fun aKeptMapIsShownAtOnceAndItsETagSentBackAsItCame() =
        runTest {
            val source = sourceOf(storeWith(index("old"))) { file(index("new")) }
            assertEquals(
                listOf("old" to Freshness.Checking, "new" to Freshness.Fresh),
                source.seen(),
            )
            assertEquals("W/\"old\"", asked.single().headers[HttpHeaders.IfNoneMatch])
        }

    @Test
    fun anUnchangedMapIsTheKeptOneAndFresh() =
        runTest {
            val store = storeWith(index("old"))
            val source = sourceOf(store) { respond("", HttpStatusCode.NotModified) }
            assertEquals(
                listOf("old" to Freshness.Checking, "old" to Freshness.Fresh),
                source.seen(),
            )
            assertEquals(index("old"), store.files[INDEX]?.text)
            assertEquals(listOf(INDEX), store.checked)
        }

    @Test
    fun whateverGoesWrongTheKeptMapIsShownAsNotRefreshedAndStaysKept() =
        runTest {
            for ((what, site) in anyFailure) {
                val store = storeWith(index("old"))
                assertEquals(
                    listOf("old" to Freshness.Checking, "old" to Freshness.NotRefreshed),
                    sourceOf(store, site).seen(),
                    what,
                )
                assertEquals(index("old"), store.files[INDEX]?.text, what)
                assertEquals(emptyList(), store.checked, what)
            }
        }

    @Test
    fun aCopyIsBroughtUpToDateWithNoOneWatching() =
        runTest {
            val store = storeWith(index("old"))
            assertTrue(sourceOf(store) { file(index("new")) }.refreshCopy())
            assertEquals(KeptFile(index("new"), "W/\"new\""), store.files[INDEX])
            assertEquals("W/\"old\"", asked.single().headers[HttpHeaders.IfNoneMatch])
            val unchanged = sourceOf(store) { respond("", HttpStatusCode.NotModified) }
            assertTrue(unchanged.refreshCopy())
            assertEquals(listOf(INDEX), store.checked)
        }

    @Test
    fun aCheckThatFailsLeavesTheCopyAndSaysToAskAgain() =
        runTest {
            val busy: Site = { _ -> respond("", HttpStatusCode.TooManyRequests) }
            for ((what, site) in anyFailure + ("a refusal" to busy)) {
                val store = storeWith(index("old"))
                assertFalse(sourceOf(store, site).refreshCopy(), what)
                assertEquals(index("old"), store.files[INDEX]?.text, what)
            }
            // One that can't be read may be mended, but asking again can't make this app newer.
            assertFalse(sourceOf(storeWith(index("old"))) { file("{}") }.refreshCopy())
            val store = storeWith(index("old"))
            val newer = index("new").replace("\"schema\":6", "\"schema\":7")
            assertTrue(sourceOf(store) { file(newer) }.refreshCopy())
            assertEquals(index("old"), store.files[INDEX]?.text)
        }

    @Test
    fun withNoCopyAFailureIsSaidAndNothingIsKept() =
        runTest {
            for ((what, site) in anyFailure) {
                val store = MemoryStore()
                assertFailsWith<FileUnavailableException>(what) { sourceOf(store, site).seen() }
                assertEquals(emptyMap(), store.files, what)
            }
        }

    @Test
    fun aSlowAnswerIsStillTakenAfterTheCopyIsCalledNotRefreshed() =
        runTest {
            val source =
                sourceOf(storeWith(index("old"))) {
                    delay(10.seconds)
                    file(index("new"))
                }
            assertEquals(
                listOf(
                    "old" to Freshness.Checking,
                    "old" to Freshness.NotRefreshed,
                    "new" to Freshness.Fresh,
                ),
                source.seen(),
            )
        }

    @Test
    fun aSlowFailureSaysNotRefreshedOnce() =
        runTest {
            val source =
                sourceOf(storeWith(index("old"))) {
                    delay(10.seconds)
                    throw IOException("No network")
                }
            assertEquals(
                listOf("old" to Freshness.Checking, "old" to Freshness.NotRefreshed),
                source.seen(),
            )
        }

    /** When each state came, in seconds from asking. */
    @OptIn(ExperimentalCoroutinesApi::class) // For the test's clock.
    private suspend fun TestScope.timesOf(source: PublishedMapSource): List<Pair<Freshness, Long>> =
        source.map().map { it.freshness to currentTime / 1000 }.toList()

    @Test
    fun theCopyComesAtOnceAndIsCalledNotRefreshedAtThreeSeconds() =
        runTest {
            val source =
                sourceOf(storeWith(index("old"))) {
                    delay(10.seconds)
                    file(index("new"))
                }
            assertEquals(
                listOf(
                    Freshness.Checking to 0L,
                    Freshness.NotRefreshed to 3L,
                    Freshness.Fresh to 10L,
                ),
                timesOf(source),
            )
        }

    @Test
    fun aSlowWriteDoesNotCallAFreshMapOld() =
        runTest {
            val slow = MemoryStore(storeWith(index("old")).files, writeTakes = 10.seconds)
            val source =
                sourceOf(slow) {
                    delay(2.seconds)
                    file(index("new"))
                }
            assertEquals(
                listOf("old" to Freshness.Checking, "new" to Freshness.Fresh),
                source.seen(),
            )
        }

    @Test
    fun anETagThatCannotBeSentIsLeftOut() =
        runTest {
            for (etag in listOf("a\nb", "\"ñ\"")) {
                val store = MemoryStore(mutableMapOf(INDEX to KeptFile(index("old"), etag)))
                val source = sourceOf(store) { file(index("new")) }
                assertEquals(
                    listOf("old" to Freshness.Checking, "new" to Freshness.Fresh),
                    source.seen(),
                )
                assertNull(asked.last().headers[HttpHeaders.IfNoneMatch])
            }
        }

    @Test
    fun aScreenThatStopsListeningStopsTheAsking() =
        runTest {
            var isStopped = false
            val source =
                sourceOf(storeWith(index("old"))) {
                    try {
                        awaitCancellation()
                    } finally {
                        isStopped = true
                    }
                }
            val listening = launch { source.map().collect() }
            delay(1.seconds)
            assertEquals(1, asked.size)
            listening.cancelAndJoin()
            assertTrue(isStopped)
        }

    @Test
    fun jsonThatIsNoMapIsSaidAsItIs() =
        runTest {
            val store = storeWith(index("old"))
            assertFailsWith<UnreadableFileException> { sourceOf(store) { file("[]") }.seen() }
            assertEquals(index("old"), store.files[INDEX]?.text)
        }

    @Test
    fun aMapForANewerAppIsSaidAsItIsAndNotKept() =
        runTest {
            val store = storeWith(index("old"))
            val newer = index("new").replace("\"schema\":6", "\"schema\":7")
            assertFailsWith<MapTooNewException> { sourceOf(store) { file(newer) }.seen() }
            assertEquals(index("old"), store.files[INDEX]?.text)
        }

    @Test
    fun aCopyThisBuildCannotReadIsAsGoodAsNone() =
        runTest {
            val source = sourceOf(storeWith("{\"schema\":5}")) { file(index("new")) }
            assertEquals(listOf("new" to Freshness.Fresh), source.seen())
            assertNull(asked.single().headers[HttpHeaders.IfNoneMatch])
        }

    @Test
    fun aPhoneWithNoRoomStillShowsTheMap() =
        runTest {
            for (failure in listOf(IOException("No room"), IllegalStateException("Broken"))) {
                val source = sourceOf(MemoryStore(failure = failure)) { file(index("new")) }
                assertEquals(listOf("new" to Freshness.Fresh), source.seen())
            }
        }

    @Test
    fun aLineFileIsKeptAndUsedWhenTheSiteGivesNone() =
        runTest {
            val url = PublishedMapAddresses.lineUrl("v1")
            val text = """{"schema":2,"id":"v1","shape":null}"""
            val line = LineFile(line = null, pass = null)
            val store = MemoryStore()
            assertEquals(line, sourceOf(store) { file(text) }.lineFile("v1"))
            assertEquals(text, store.files[url]?.text)
            for ((what, site) in anyFailure) {
                assertEquals(line, sourceOf(store, site).lineFile("v1"), what)
            }
            assertFailsWith<FileUnavailableException> {
                sourceOf(store) { respond(PAGE) }.lineFile("v2")
            }
            assertFailsWith<UnreadableFileException> {
                sourceOf(store) { file(text) }.lineFile("v2")
            }
        }

    @OptIn(ExperimentalCoroutinesApi::class) // For the test's clock.
    @Test
    fun aSlowLineFileWaitsThreeSecondsForItsCopy() =
        runTest {
            val store = MemoryStore()
            store.files[PublishedMapAddresses.lineUrl("v1")] =
                KeptFile("""{"id":"v1","shape":null}""", etag = null)
            val source =
                sourceOf(store) {
                    delay(10.seconds)
                    file("")
                }
            source.lineFile("v1")
            assertEquals(3.seconds.inWholeMilliseconds, currentTime)
        }
}
