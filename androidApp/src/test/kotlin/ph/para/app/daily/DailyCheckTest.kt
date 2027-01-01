package ph.para.app.daily

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import kotlinx.coroutines.test.runTest
import ph.para.app.MemoryStore
import ph.para.shared.data.FareSource
import ph.para.shared.data.PublishedMapAddresses
import ph.para.shared.data.PublishedMapSource
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals

private const val MAP = PublishedMapAddresses.INDEX_URL
private const val FARES = PublishedMapAddresses.FARES_URL

class DailyCheckTest {
    private val site =
        mapOf(
            MAP to """{"schema":6,"published_at":"new","variants":[],"stops":[],"links":[]}""",
            FARES to """{"schema":1,"free":[],"by_distance":[],"by_station":[]}""",
        )

    /** Checks with one of the files out of reach, or neither. */
    private suspend fun check(
        store: MemoryStore,
        missing: String?,
    ): Boolean {
        val client =
            HttpClient(
                MockEngine { request ->
                    val url = request.url.toString()
                    if (url == missing) throw IOException("No network")
                    respond(site.getValue(url))
                },
            )
        return DailyCheck(
            PublishedMapSource(client, store),
            FareSource(client, store, { "" }),
        ).run()
    }

    @Test
    fun bothAreKept() =
        runTest {
            val store = MemoryStore()
            assertEquals(true, check(store, missing = null))
            assertEquals(site, store.files.mapValues { it.value.text })
        }

    @Test
    fun oneThatFailsHoldsUpNoOtherAndIsWorthAskingForAgain() =
        runTest {
            for (missing in listOf(MAP, FARES)) {
                val store = MemoryStore()
                assertEquals(false, check(store, missing))
                assertEquals(site.keys - missing, store.files.keys.toSet())
            }
        }
}
