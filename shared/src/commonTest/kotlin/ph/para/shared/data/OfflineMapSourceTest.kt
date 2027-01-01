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
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

private const val CHUNK = 512 * 1024
private const val STYLE = """{"layers":[],"sources":{},"sprite":"https://tiles.para.ph/s/ofm",
    "glyphs":"https://tiles.para.ph/f/{fontstack}/{range}.pbf"}"""

class OfflineMapSourceTest {
    private val asked = mutableListOf<HttpRequestData>()

    /** What the server holds. */
    private var tiles = ByteArray(CHUNK * 3 + 100) { (it % 251).toByte() }
    private var builtOn = "2026-12-18"

    /** Answers the next asking for the tiles in place of the server. */
    private var tilesAnswer: (MockRequestHandleScope.(HttpRequestData) -> HttpResponseData)? = null
    private var isOffered = true

    private val asksForTiles get() =
        asked.filter {
            it.url.segments
                .last()
                .endsWith(".pmtiles")
        }

    private fun description() =
        """{"schema":1,"file":"parapo-$builtOn.pmtiles","bytes":${tiles.size},
        "sha256":"${MemoryOfflineMapStore.sumOf(tiles)}","built_at":"${builtOn}T12:00:00Z"}"""

    private fun MockRequestHandleScope.answer(request: HttpRequestData): HttpResponseData {
        val path = request.url.toString().removePrefix("https://tiles.para.ph/")
        return when {
            path == "offline/v1/metro-manila.json" && isOffered -> respond(description())
            path.startsWith("offline/v1/parapo-") -> tilesFrom(request)
            path == "styles/positron" -> respond(STYLE)
            path.startsWith("s/ofm") || path.startsWith("f/") -> respond("small")
            else -> respond("Not found.", HttpStatusCode.NotFound)
        }
    }

    private fun MockRequestHandleScope.tilesFrom(request: HttpRequestData): HttpResponseData {
        tilesAnswer?.let {
            tilesAnswer = null
            return it(request)
        }
        return respond(tiles.copyOfRange(from(request), tiles.size), HttpStatusCode.PartialContent)
    }

    private fun from(request: HttpRequestData) =
        checkNotNull(request.headers[HttpHeaders.Range])
            .removePrefix("bytes=")
            .removeSuffix("-")
            .toInt()

    private fun TestScope.sourceOf(store: OfflineMapStore): OfflineMapSource {
        val clock = StandardTestDispatcher(testScheduler)
        val config =
            MockEngineConfig().apply {
                dispatcher = clock
                addHandler { request ->
                    asked += request
                    answer(request)
                }
            }
        val fonts = setOf(listOf("Livvic Medium", "Noto Sans Regular"))
        val client = HttpClient(MockEngine(config))
        return OfflineMapSource(client, MemoryFileStore(), store, { fonts }, clock)
    }

    private fun MemoryOfflineMapStore.tiles() = files.values.single()[OfflineMapFiles.TILES]

    @Test
    fun theWholeMapComesAsOneFileAndIsKept() =
        runTest {
            val store = MemoryOfflineMapStore()
            val source = sourceOf(store)
            val progress = mutableListOf<DownloadProgress>()
            assertEquals(DownloadResult.Done, source.download { progress += it })
            assertContentEquals(tiles, store.tiles())
            assertEquals(1, asksForTiles.size)
            val whole = tiles.size.toLong()
            assertEquals(
                listOf(0L, CHUNK * 1L, CHUNK * 2L, CHUNK * 3L, whole),
                progress.map { it.doneBytes },
            )
            assertEquals(setOf(whole), progress.map { it.totalBytes }.toSet())
            assertEquals(
                "parapo-2026-12-18.pmtiles",
                source.kept.value
                    ?.map
                    ?.file,
            )
        }

    @Test
    fun itsLettersAndMarkersComeWithItInAHandfulOfRequests() =
        runTest {
            val store = MemoryOfflineMapStore()
            sourceOf(store).download {}
            val files = store.files.values.single()
            val letters =
                files.filterKeys {
                    it.startsWith(
                        "letters/Livvic Medium,Noto Sans Regular/",
                    )
                }
            // Every range is there, or the map library would draw nothing of a tile that uses it.
            assertEquals(256, letters.size)
            val fetched =
                letters.filterValues { it.isNotEmpty() }.keys.map {
                    it.substringAfterLast(
                        '/',
                    )
                }
            assertEquals(
                setOf(
                    "0-255.pbf",
                    "256-511.pbf",
                    "7680-7935.pbf",
                    "8192-8447.pbf",
                    "8448-8703.pbf",
                ),
                fetched.toSet(),
            )
            assertEquals(
                setOf("markers.json", "markers.png", "markers@2x.json", "markers@2x.png"),
                files.keys
                    .filter {
                        it.startsWith(
                            "sprite/",
                        )
                    }.map { it.substringAfter('/') }
                    .toSet(),
            )
            assertTrue(asked.size < 15, "${asked.size} requests")
        }

    @Test
    fun aDownloadGoesOnFromWhereTheSignalDropped() =
        runTest {
            val store = MemoryOfflineMapStore()
            val source = sourceOf(store)
            tilesAnswer = { respond(tiles.copyOf(CHUNK + 10), HttpStatusCode.PartialContent) }
            assertEquals(DownloadResult.Stopped(), source.download {})
            assertNull(source.kept.value)
            tilesAnswer = { throw IOException("No network") }
            assertEquals(DownloadResult.Stopped(), source.download {})

            val progress = mutableListOf<DownloadProgress>()
            assertEquals(DownloadResult.Done, source.download { progress += it })
            assertEquals("bytes=${CHUNK + 10}-", asksForTiles.last().headers[HttpHeaders.Range])
            assertEquals(CHUNK + 10L, progress.first().doneBytes)
            assertContentEquals(tiles, store.tiles())
        }

    @Test
    fun aServerThatSendsTheWholeOfItStartsItOver() =
        runTest {
            val store = MemoryOfflineMapStore()
            val source = sourceOf(store)
            tilesAnswer = { respond(tiles.copyOf(CHUNK), HttpStatusCode.PartialContent) }
            source.download {}
            tilesAnswer = { respond(tiles, HttpStatusCode.OK) }
            assertEquals(DownloadResult.Done, source.download {})
            assertContentEquals(tiles, store.tiles())
        }

    @Test
    fun refusedItWaitsAndKeepsWhatCame() =
        runTest {
            val store = MemoryOfflineMapStore()
            val source = sourceOf(store)
            tilesAnswer = { respond(tiles.copyOf(CHUNK), HttpStatusCode.PartialContent) }
            source.download {}
            tilesAnswer = {
                val wait = headersOf(HttpHeaders.RetryAfter, "60")
                respond("Too many", HttpStatusCode.TooManyRequests, wait)
            }
            val refused = assertIs<DownloadResult.Stopped>(source.download {})
            assertContains(60.seconds..75.seconds, assertNotNull(refused.askAgainIn))
            assertEquals(CHUNK, store.tiles()?.size)
        }

    @Test
    fun aFileThatIsNotWhatWasPromisedIsNeverUsed() =
        runTest {
            val store = MemoryOfflineMapStore()
            val source = sourceOf(store)
            for (wrong in listOf(tiles.copyOf().also { it[5] = 0 }, tiles + 1)) {
                tilesAnswer = { respond(wrong, HttpStatusCode.PartialContent) }
                assertEquals(DownloadResult.Broken, source.download {})
                assertNull(source.kept.value)
                assertEquals(0, store.tiles()?.size)
            }
            assertEquals(DownloadResult.Done, source.download {})
        }

    @Test
    fun theMapInUseStaysUntilTheNextIsWhole() =
        runTest {
            val store = MemoryOfflineMapStore()
            val source = sourceOf(store)
            source.download {}
            assertEquals(DownloadResult.Done, source.download {})
            assertEquals(1, asksForTiles.size, "The same map is not fetched twice")

            builtOn = "2027-01-18"
            tiles = ByteArray(CHUNK) { 3 }
            tilesAnswer = { respond(tiles.copyOf(9), HttpStatusCode.PartialContent) }
            source.download {}
            assertEquals(
                "parapo-2026-12-18.pmtiles",
                source.kept.value
                    ?.map
                    ?.file,
            )
            source.download {}
            assertEquals(
                "parapo-2027-01-18.pmtiles",
                source.kept.value
                    ?.map
                    ?.file,
            )
            // The old one may still be on the screen, so it goes the next time the app starts.
            assertEquals(2, store.whole.size)
            source.load()
            assertEquals(listOf("parapo-2027-01-18.pmtiles"), store.whole.map { it.file })
        }

    @Test
    fun aPhoneWithNoRoomIsToldBeforeAnythingIsFetched() =
        runTest {
            val store = MemoryOfflineMapStore(free = tiles.size.toLong())
            assertEquals(DownloadResult.NoRoom, sourceOf(store).download {})
            assertEquals(1, asked.size)
            store.free = Long.MAX_VALUE
            store.isFull = true
            assertEquals(DownloadResult.NoRoom, sourceOf(store).download {})
        }

    @Test
    fun aServerWithNoMapToOfferSaysSo() =
        runTest {
            isOffered = false
            val source = sourceOf(MemoryOfflineMapStore())
            assertEquals(DownloadResult.NotOffered, source.download {})
            assertTrue(assertFailsWith<FileUnavailableException> { source.offered() }.isMissing)
        }

    @Test
    fun removedNothingOfItIsLeft() =
        runTest {
            val store = MemoryOfflineMapStore()
            val source = sourceOf(store)
            source.download {}
            source.remove()
            assertNull(source.kept.value)
            assertTrue(store.files.isEmpty())
        }

    @Test
    fun aDescriptionThatCannotBeReadIsRefused() {
        val good = description()
        val read = { text: String -> keptOfflineMapOrNull(text) }
        assertEquals(tiles.size.toLong(), read(good)?.bytes)
        assertEquals(read(good), read(checkNotNull(read(good)).toJson()))
        for ((from, to) in listOf(
            "\"schema\":1" to "\"schema\":2",
            "parapo-2026-12-18.pmtiles" to "../parapo.pmtiles",
            "parapo-2026-12-18.pmtiles" to "parapo.zip",
            "\"bytes\":" to "\"bytes\":-",
            "T12:00:00Z" to "",
            "\"sha256\":\"0" to "\"sha256\":\"/",
        )) {
            assertNull(read(good.replace(from, to)), to)
        }
    }
}
