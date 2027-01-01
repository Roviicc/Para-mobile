package ph.para.shared.data

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockEngineConfig
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import ph.para.shared.domain.PricedRide
import ph.para.shared.domain.RideFare
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val URL = PublishedMapAddresses.FARES_URL

private typealias FareSite = suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData

class FareSourceTest {
    private val asked = mutableListOf<HttpRequestData>()

    /** A file whose jeep costs so many pesos. */
    private fun file(
        pesos: Int,
        schema: Int = 1,
    ) = """{"schema":$schema,"free":[],"by_station":[],"by_distance":[{"mode":"jeepney","rules":[
        {"from":"2026-01-01","minimum":${pesos}00,"minimum_km":4,"per_km":200,
        "discount_percent":20,"round_to":25,"source":"Made up"}]}]}"""

    private fun TestScope.sourceOf(
        store: MapFileStore,
        shipped: suspend () -> String = { file(pesos = 10) },
        site: FareSite,
    ): FareSource {
        val clock = StandardTestDispatcher(testScheduler)
        val config =
            MockEngineConfig().apply {
                dispatcher = clock
                addHandler { request ->
                    asked += request
                    site(request)
                }
            }
        return FareSource(HttpClient(MockEngine(config)), store, shipped, clock)
    }

    /** What a jeep costs by each of the fares a screen is given. */
    private suspend fun FareSource.seen(): List<String?> =
        fares().toList().map { fares ->
            val ride = PricedRide("jeepney", null, 900.0, null, null, "2026-12-31")
            (fares.of(ride) as? RideFare.Pesos)?.fare?.regular
        }

    private fun MockRequestHandleScope.answer(text: String) =
        respond(text, HttpStatusCode.OK, headersOf(HttpHeaders.ETag, "\"new\""))

    @Test
    fun theCopyInTheAppServesUntilTheSitesComes() =
        runTest {
            val store = MemoryFileStore()
            assertEquals(
                listOf<String?>("₱10", "₱14"),
                sourceOf(store) { answer(file(pesos = 14)) }.seen(),
            )
            assertEquals(KeptFile(file(pesos = 14), "\"new\""), store.files[URL])
        }

    @Test
    fun aFetchedCopyWinsOverTheAppsOwnAndItsETagIsSentBack() =
        runTest {
            val store = MemoryFileStore(URL to KeptFile(file(pesos = 12), "\"old\""))
            val source = sourceOf(store) { respond("", HttpStatusCode.NotModified) }
            assertEquals(setOf<String?>("₱12"), source.seen().toSet())
            assertEquals("\"old\"", asked.single().headers[HttpHeaders.IfNoneMatch])
        }

    @Test
    fun faresCheckedWithNoOneWatchingAreThereWhenSomeoneIs() =
        runTest {
            val store = MemoryFileStore(URL to KeptFile(file(pesos = 12), "\"old\""))
            var hasNetwork = true
            val source =
                sourceOf(store) {
                    if (!hasNetwork) throw IOException("No network")
                    answer(file(pesos = 14))
                }
            source.seen()
            assertTrue(source.refreshCopy())
            hasNetwork = false
            assertFalse(source.refreshCopy())
            assertEquals(listOf<String?>("₱14"), source.seen())
            assertEquals(file(pesos = 14), store.files[URL]?.text)
        }

    @Test
    fun theSameFaresReadAgainAreEqualSoNothingIsDrawnAnew() =
        runTest {
            val source = sourceOf(MemoryFileStore()) { answer(file(pesos = 14)) }
            assertEquals(source.fares().toList().last(), source.fares().toList().first())
        }

    @Test
    fun whateverGoesWrongTheLastGoodCopyStays() =
        runTest {
            val wrong =
                mapOf<String, FareSite>(
                    "no network" to { _ -> throw IOException("No network") },
                    "a page in place of the file" to { _ -> respond("<!doctype html>") },
                    "a server's error" to { _ ->
                        respond("{}", HttpStatusCode.InternalServerError)
                    },
                    "a file for a newer app" to { _ -> answer(file(pesos = 14, schema = 2)) },
                    "a file with a part that can't be read" to { _ ->
                        answer(file(pesos = 14).replace("\"per_km\":200", "\"per_km\":\"200\""))
                    },
                    "JSON that is no file" to { _ -> answer("[]") },
                )
            for ((what, site) in wrong) {
                val kept = KeptFile(file(pesos = 12), "\"old\"")
                val store = MemoryFileStore(URL to kept)
                assertEquals(listOf<String?>("₱12"), sourceOf(store, site = site).seen(), what)
                assertEquals(kept, store.files[URL], what)
            }
        }

    @Test
    fun aPhoneTooFullToKeepNewFaresGoesOnShowingThem() =
        runTest {
            for (kept in listOf(null, URL to KeptFile(file(pesos = 12), "\"old\""))) {
                val full = MemoryFileStore(*listOfNotNull(kept).toTypedArray(), isFull = true)
                var hasNetwork = true
                val source =
                    sourceOf(full) {
                        if (!hasNetwork) throw IOException("No network")
                        answer(file(pesos = 14))
                    }
                source.seen()
                // Asked for whole again, as they are still to be kept.
                assertFalse(source.refreshCopy())
                assertNull(asked.last().headers[HttpHeaders.IfNoneMatch])
                hasNetwork = false
                assertEquals(setOf<String?>("₱14"), source.seen().toSet())
            }
        }

    @Test
    fun aKeptCopyThisBuildCannotReadIsAsGoodAsNone() =
        runTest {
            val store = MemoryFileStore(URL to KeptFile(file(pesos = 12, schema = 2), "\"old\""))
            val source = sourceOf(store) { throw IOException("No network") }
            assertEquals(listOf<String?>("₱10"), source.seen())
            assertNull(asked.single().headers[HttpHeaders.IfNoneMatch])
        }

    @Test
    fun aBrokenCopyInTheAppIsNoFareAndNotACrash() =
        runTest {
            val broken =
                listOf<suspend () -> String>(
                    { "" },
                    { "{}" },
                    { file(pesos = 10, schema = 2) },
                    { throw IOException("No such file") },
                )
            for (shipped in broken) {
                val source =
                    sourceOf(MemoryFileStore(), shipped) { throw IOException("No network") }
                assertEquals(listOf<String?>(null), source.seen())
            }
        }
}
