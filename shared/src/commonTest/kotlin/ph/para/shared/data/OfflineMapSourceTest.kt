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
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import kotlinx.io.IOException
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

private const val CHUNK = 256 * 1024
private const val STYLE = """{"layers":[],"sources":{},"sprite":"https://tiles.para.ph/s/ofm",
    "glyphs":"https://tiles.para.ph/f/{fontstack}/{range}.pbf"}"""

@OptIn(ExperimentalCoroutinesApi::class) // For the test's clock.
class OfflineMapSourceTest {
    private val asked = mutableListOf<HttpRequestData>()
    private val kept = MemoryFileStore()
    private val fonts = mutableSetOf(listOf("Livvic Medium", "Noto Sans Regular"))

    /** What the server holds. */
    private var tiles = ByteArray(CHUNK * 3 + 100) { (it % 251).toByte() }
    private var builtOn = "2026-12-18"
    private var etag = "\"first\""

    /** Answers the next asking for the tiles in place of the server. */
    private var tilesAnswer: (MockRequestHandleScope.(HttpRequestData) -> HttpResponseData)? = null
    private var isOffered = true
    private var lettersUntilTheSignalDrops = Int.MAX_VALUE

    /** Answers every asking for the description in place of the server. */
    private var descriptionAnswer: (MockRequestHandleScope.() -> HttpResponseData)? = null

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
        val inPlace = descriptionAnswer
        return when {
            path == "offline/v1/metro-manila.json" && inPlace != null -> inPlace()

            path == "offline/v1/metro-manila.json" && isOffered -> respond(description())

            path.startsWith("offline/v1/parapo-") -> tilesFrom(request)

            path == "styles/positron" -> respond(STYLE)

            path.startsWith(
                "f/",
            ) && lettersUntilTheSignalDrops-- <= 0 -> throw IOException("No network")

            path.startsWith("s/ofm") || path.startsWith("f/") -> respond("small")

            else -> respond("Not found.", HttpStatusCode.NotFound)
        }
    }

    private fun MockRequestHandleScope.tilesFrom(request: HttpRequestData): HttpResponseData {
        tilesAnswer?.let {
            tilesAnswer = null
            return it(request)
        }
        return part(request)
    }

    /** From where it was asked for, `until` the signal drops. */
    private fun MockRequestHandleScope.part(
        request: HttpRequestData,
        until: Int = tiles.size,
        of: ByteArray = tiles,
    ): HttpResponseData {
        val said = "bytes ${from(request)}-${of.size - 1}/${of.size}"
        val bytes = of.copyOfRange(from(request), until)
        return respond(
            bytes,
            HttpStatusCode.PartialContent,
            headersOf(
                HttpHeaders.ContentRange to listOf(said),
                HttpHeaders.ETag to listOf(etag),
            ),
        )
    }

    private fun from(request: HttpRequestData) =
        checkNotNull(request.headers[HttpHeaders.Range])
            .removePrefix("bytes=")
            .removeSuffix("-")
            .toInt()

    private var refusals = 0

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
        val client = HttpClient(MockEngine(config))
        return OfflineMapSource(
            client,
            kept,
            store,
            { fonts },
            clock,
            testTimeSource,
        ) { refusals++ }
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
            tilesAnswer = { part(it, until = CHUNK + 10) }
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
            tilesAnswer = { part(it, until = CHUNK) }
            source.download {}
            tilesAnswer = {
                val length = headersOf(HttpHeaders.ContentLength, "${tiles.size}")
                respond(tiles, HttpStatusCode.OK, length)
            }
            assertEquals(DownloadResult.Done, source.download {})
            assertContentEquals(tiles, store.tiles())
        }

    @Test
    fun refusedItWaitsAndKeepsWhatCame() =
        runTest {
            val store = MemoryOfflineMapStore()
            val source = sourceOf(store)
            tilesAnswer = { part(it, until = CHUNK) }
            source.download {}
            tilesAnswer = {
                val wait = headersOf(HttpHeaders.RetryAfter, "60")
                respond("Too many", HttpStatusCode.TooManyRequests, wait)
            }
            val refused = assertIs<DownloadResult.Stopped>(source.download {})
            assertContains(60.seconds..75.seconds, assertNotNull(refused.askAgainIn))
            assertEquals(CHUNK, store.tiles()?.size)
            assertEquals(1, refusals)

            // Started again too soon, it sends the server nothing more.
            val count = asksForTiles.size
            assertIs<DownloadResult.Stopped>(source.download {})
            assertEquals(count, asksForTiles.size)
            delay(75.seconds)
            assertEquals(DownloadResult.Done, source.download {})
        }

    @Test
    fun aCheckThatLearnsNothingIsNotCalledDone() =
        runTest {
            val source = sourceOf(MemoryOfflineMapStore())
            source.download {}
            descriptionAnswer = { throw IOException("No network") }
            assertEquals(DownloadResult.Stopped(), source.download {})
            descriptionAnswer = { respond("", HttpStatusCode.NotFound) }
            assertEquals(DownloadResult.NotOffered, source.download {})
            descriptionAnswer = { respond("", HttpStatusCode.TooManyRequests) }
            assertNotNull(assertIs<DownloadResult.Stopped>(source.download {}).askAgainIn)
            assertNotNull(source.kept.value)
        }

    @Test
    fun aServerThatGoesBackToAnEarlierBuildIsFollowedOnce() =
        runTest {
            val store = MemoryOfflineMapStore()
            val source = sourceOf(store)
            source.download {}
            builtOn = "2026-11-18"
            tiles = ByteArray(CHUNK) { 3 }
            source.download {}
            val next = sourceOf(store)
            next.load()
            assertEquals(
                "parapo-2026-11-18.pmtiles",
                next.kept.value
                    ?.map
                    ?.file,
            )
            val count = asksForTiles.size
            assertEquals(DownloadResult.Done, next.download {})
            assertEquals(count, asksForTiles.size)
        }

    @Test
    fun aWrongAnswerDoesNotCostWhatHasCome() =
        runTest {
            val store = MemoryOfflineMapStore()
            val source = sourceOf(store)
            tilesAnswer = { part(it, until = CHUNK) }
            source.download {}
            val wrong: List<MockRequestHandleScope.(HttpRequestData) -> HttpResponseData> =
                listOf(
                    { respond("Down", headers = headersOf(HttpHeaders.ContentLength, "4")) },
                    { respond("Down, and nobody says how long this is") },
                    {
                        val part = headersOf(HttpHeaders.ContentRange, "bytes 0-9/${tiles.size}")
                        respond("0123456789", HttpStatusCode.PartialContent, part)
                    },
                    { throw IOException("No network") },
                )
            for (answer in wrong) {
                tilesAnswer = answer
                assertEquals(DownloadResult.Stopped(), source.download {})
                assertEquals(CHUNK, store.tiles()?.size)
            }
            // The server's file ends before this. Asking again would bring the same.
            tilesAnswer = { respond("", HttpStatusCode.RequestedRangeNotSatisfiable) }
            assertEquals(DownloadResult.Broken, source.download {})
            assertEquals(0, store.tiles()?.size)
        }

    /** Begins a download of December's build, and has the server move on to January's. */
    private suspend fun beginAndMoveOn(source: OfflineMapSource): ByteArray {
        tilesAnswer = { part(it, until = CHUNK) }
        source.download {}
        val december = tiles
        builtOn = "2027-01-18"
        tiles = ByteArray(CHUNK * 2) { 3 }
        return december
    }

    @Test
    fun aDownloadThatWasBegunIsFinishedThoughTheServerHasMovedOn() =
        runTest {
            val source = sourceOf(MemoryOfflineMapStore())
            val december = beginAndMoveOn(source)
            tilesAnswer = { part(it, until = december.size, of = december) }
            assertEquals(DownloadResult.Done, source.download {})
            val request = asksForTiles.last()
            assertEquals("parapo-2026-12-18.pmtiles", request.url.segments.last())
            assertEquals("bytes=$CHUNK-", request.headers[HttpHeaders.Range])
            assertEquals("\"first\"", request.headers[HttpHeaders.IfRange])
            // And January's comes the next time.
            source.download {}
            assertEquals(
                "parapo-2027-01-18.pmtiles",
                source.kept.value
                    ?.map
                    ?.file,
            )
        }

    @Test
    fun aBegunBuildTheServerNoLongerHasGivesWayToTheNewest() =
        runTest {
            val store = MemoryOfflineMapStore()
            val source = sourceOf(store)
            beginAndMoveOn(source)
            tilesAnswer = { respond("", HttpStatusCode.NotFound) }
            assertEquals(DownloadResult.Done, source.download {})
            assertEquals(
                "parapo-2027-01-18.pmtiles",
                source.kept.value
                    ?.map
                    ?.file,
            )
            assertEquals(1, store.files.size)
        }

    @Test
    fun aBegunBuildThatBecameAnotherFileGivesWayToTheNewest() =
        runTest {
            val source = sourceOf(MemoryOfflineMapStore())
            beginAndMoveOn(source)
            tilesAnswer = {
                val headers =
                    headersOf(
                        HttpHeaders.ContentLength to listOf("4"),
                        HttpHeaders.ETag to listOf("\"other\""),
                    )
                respond("Else", HttpStatusCode.OK, headers)
            }
            assertEquals(DownloadResult.Done, source.download {})
            assertEquals(
                "parapo-2027-01-18.pmtiles",
                source.kept.value
                    ?.map
                    ?.file,
            )
        }

    @Test
    fun aBegunBuildThatComesOutWrongGivesWayTheNextTime() =
        runTest {
            val source = sourceOf(MemoryOfflineMapStore())
            val december = beginAndMoveOn(source)
            val wrong = december.copyOf().also { it[CHUNK] = (it[CHUNK] + 1).toByte() }
            tilesAnswer = { part(it, until = wrong.size, of = wrong) }
            assertEquals(DownloadResult.Broken, source.download {})
            assertEquals(DownloadResult.Done, source.download {})
            assertEquals(
                "parapo-2027-01-18.pmtiles",
                source.kept.value
                    ?.map
                    ?.file,
            )
        }

    @Test
    fun aPartKeptBeforeTheAppNotedWhatItBeganIsUsedOnlyForTheSameBuild() =
        runTest {
            for (hasMovedOn in listOf(false, true)) {
                val store = MemoryOfflineMapStore()
                val source = sourceOf(store)
                tilesAnswer = { part(it, until = CHUNK) }
                source.download {}
                store.forgetStarted()
                if (hasMovedOn) {
                    builtOn = "2027-02-18"
                    tiles = ByteArray(CHUNK * 2) { 5 }
                }
                assertEquals(DownloadResult.Done, source.download {})
                val from = if (hasMovedOn) 0 else CHUNK
                assertEquals("bytes=$from-", asksForTiles.last().headers[HttpHeaders.Range])
                assertEquals(1, store.files.size)
            }
        }

    @Test
    fun aPhoneThatFillsUpWhileFinishingGivesUpThePart() =
        runTest {
            val store = MemoryOfflineMapStore()
            val source = sourceOf(store)
            beginAndMoveOn(source)
            store.isFull = true
            assertEquals(DownloadResult.NoRoom, source.download {})
            assertTrue(store.files.isEmpty())
        }

    @Test
    fun aFirstAskingNamesNoFileAndAWeakNameIsNeverSent() =
        runTest {
            etag = "W/\"weak\""
            val source = sourceOf(MemoryOfflineMapStore())
            tilesAnswer = { part(it, until = CHUNK) }
            source.download {}
            source.download {}
            assertEquals(listOf(null, null), asksForTiles.map { it.headers[HttpHeaders.IfRange] })
        }

    @Test
    fun aPoorSignalStillGetsSomewhere() =
        runTest {
            val store = MemoryOfflineMapStore()
            val source = sourceOf(store)
            for (got in listOf(1_000, 2_000)) {
                tilesAnswer = { part(it, until = got) }
                source.download {}
                assertEquals(got, store.tiles()?.size)
            }
        }

    @Test
    fun aMapWithoutTheLettersOfAnUpdatedAppGetsThoseAlone() =
        runTest {
            val store = MemoryOfflineMapStore()
            sourceOf(store).download {}
            fonts += setOf(listOf("New Font"))
            val updated = sourceOf(store)
            updated.load()
            assertNull(updated.kept.value)
            assertTrue(updated.lacksLetters)

            // Broken off after some of them, the rest still come.
            lettersUntilTheSignalDrops = 2
            assertEquals(DownloadResult.Stopped(), updated.download {})
            lettersUntilTheSignalDrops = Int.MAX_VALUE
            assertEquals(DownloadResult.Done, updated.download {})
            assertEquals(1, asksForTiles.size)
            val its =
                store.files.values
                    .single()
                    .filterKeys { "/New Font/" in it }
            assertEquals(256, its.size)
            assertEquals(5, its.values.count { it.isNotEmpty() })
            assertNotNull(updated.kept.value)
            assertFalse(updated.lacksLetters)
        }

    @Test
    fun theStyleTheMapDrawsFromIsLeftAlone() =
        runTest {
            sourceOf(MemoryOfflineMapStore()).download {}
            assertEquals(emptySet(), kept.files.keys.toSet())
        }

    @Test
    fun aFileThatIsNotWhatWasPromisedIsNeverUsed() =
        runTest {
            val store = MemoryOfflineMapStore()
            val source = sourceOf(store)
            val changed = tiles.copyOf().also { it[5] = 0 }
            // One of another size is known for it before any of it is kept.
            for (wrong in listOf(changed, tiles + 1, tiles.copyOf(CHUNK))) {
                tilesAnswer = { part(it, until = wrong.size, of = wrong) }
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
            tilesAnswer = { part(it, until = 9) }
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
            sourceOf(store).load()
            assertEquals(listOf("parapo-2027-01-18.pmtiles"), store.whole.map { it.file })
        }

    @Test
    fun theKeptMapIsReadWhileAnotherIsStillComing() =
        runTest {
            val store = MemoryOfflineMapStore()
            sourceOf(store).download {}
            val source = sourceOf(store)
            source.load()
            builtOn = "2027-01-18"
            tiles = ByteArray(CHUNK) { 3 }
            val isStarted = CompletableDeferred<Unit>()
            val coming =
                launch {
                    source.download {
                        isStarted.complete(Unit)
                        awaitCancellation()
                    }
                }
            isStarted.await()
            source.load()
            assertEquals(
                "parapo-2026-12-18.pmtiles",
                source.kept.value
                    ?.map
                    ?.file,
            )
            // Given up half way, it holds up nothing after it.
            coming.cancelAndJoin()
            source.remove()
            assertNull(source.kept.value)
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
            store.isFull = false
            store.canFinish = false
            val source = sourceOf(store)
            assertEquals(DownloadResult.NoRoom, source.download {})
            assertNull(source.kept.value)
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
            "\"bytes\":" to "\"bytes\":999999",
            "T12:00:00Z" to "",
            "\"sha256\":\"0" to "\"sha256\":\"/",
        )) {
            assertNull(read(good.replace(from, to)), to)
        }
    }
}
