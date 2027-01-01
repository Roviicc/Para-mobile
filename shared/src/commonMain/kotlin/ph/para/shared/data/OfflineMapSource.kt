package ph.para.shared.data

import io.ktor.client.HttpClient
import io.ktor.client.plugins.expectSuccess
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsBytes
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.encodeURLPathPart
import io.ktor.http.isSuccess
import io.ktor.utils.io.readAvailable
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.time.Duration
import kotlin.time.TimeSource

/** What came of a download. */
public sealed interface DownloadResult {
    /** The map is on the phone, whole and checked. */
    public data object Done : DownloadResult

    /**
     * It stopped part way: the signal dropped, or the server is asked too often. What came is kept,
     * and the next download goes on from there.
     *
     * @property askAgainIn how long the server is to be left alone, when it said so.
     */
    public data class Stopped(
        val askAgainIn: Duration? = null,
    ) : DownloadResult

    /** The server has no offline map, or none that this app reads. */
    public data object NotOffered : DownloadResult

    /** The phone hasn't the room. */
    public data object NoRoom : DownloadResult

    /** All of it came, and it is not what the server said it would be. None of it is kept. */
    public data object Broken : DownloadResult
}

/** How much of the map has come, in bytes. */
public data class DownloadProgress(
    val doneBytes: Long,
    val totalBytes: Long,
)

/** How much is asked for and kept at a time. A download cut short loses no more than this. */
private const val CHUNK_BYTES = 512 * 1024

/** What has to be left over, or the phone itself suffers. */
private const val ROOM_TO_SPARE_BYTES = 20L * 1024 * 1024

/** Each letter file holds this many, and the last of all starts here. */
private const val LETTERS_IN_A_RANGE = 256
private const val LAST_RANGE = 0xFF00

/** The letters names here are written in: Latin with its accents, dashes and quotes, and ordinals. */
private val WANTED_RANGES = setOf(0x0000, 0x0100, 0x1E00, 0x2000, 0x2100)

private val SPRITE_ENDINGS = listOf(".json", ".png", "@2x.json", "@2x.png")

/** Ends a download that can go on later. */
private class StoppedException(
    val askAgainIn: Duration? = null,
    cause: Throwable? = null,
) : Exception("The download stopped", cause)

/** The phone could not keep a part of it, which a full one can't. */
private class NoRoomException(
    cause: Throwable? = null,
) : Exception("The phone has no room for the map", cause)

/**
 * The one place that asks for the whole of Metro Manila's map, for use with no signal. It is one
 * file, never tile by tile, which would take thousands of requests of a server that allows a few
 * hundred a minute to an address that many phones share.
 *
 * @param client the app's own, with its platform's engine. Open for as long as this is used.
 * @param files where the description's copy is kept.
 * @param store where the maps are kept.
 * @param fontStacks the letters the app's own map layers are set in, as a style names them.
 */
public class OfflineMapSource(
    private val client: HttpClient,
    files: MapFileStore,
    private val store: OfflineMapStore,
    private val fontStacks: suspend () -> Set<List<String>>,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    time: TimeSource = TimeSource.Monotonic,
) {
    private val files = MapFiles(client, files, time)

    /** One at a time: the commuter's own, or the monthly one. */
    private val changing = Mutex()
    private val mutableKept = MutableStateFlow<KeptOfflineMap?>(null)

    /** The map to draw with no signal, or null while there is none. [load] reads it at first. */
    public val kept: StateFlow<KeptOfflineMap?> = mutableKept.asStateFlow()

    /**
     * Reads what the phone holds. For as the app starts: no map is drawn yet, so it is also when a
     * map that a newer one replaced can go.
     */
    public suspend fun load() {
        withContext(dispatcher) {
            changing.withLock {
                attempt { store.removeReplaced() }
                mutableKept.value = attempt { store.kept() }.getOrNull()
            }
        }
    }

    /**
     * What the server offers, for its size to be shown first.
     *
     * @throws FileUnavailableException when it does not answer, or has none to offer.
     * @throws RefusedFileException when it is for a newer app.
     */
    public suspend fun offered(): OfflineMap =
        withContext(dispatcher) {
            files.latest(PublishedMapAddresses.OFFLINE_MAP_URL, ::readOfflineMap)
        }

    /**
     * Downloads the map the server has now, from where the last download of it stopped. Nothing is
     * asked for but its description when that map is already here. The one in use stays until the
     * next is whole and checked.
     *
     * @param onProgress told at the start, and as each part is kept.
     */
    public suspend fun download(onProgress: suspend (DownloadProgress) -> Unit): DownloadResult =
        withContext(dispatcher) {
            changing.withLock {
                try {
                    val map = files.latest(PublishedMapAddresses.OFFLINE_MAP_URL, ::readOfflineMap)
                    if (kept.value?.map?.sha256 == map.sha256) {
                        DownloadResult.Done
                    } else {
                        store.removeUnfinished(except = map)
                        checkRoom(map)
                        fetchLettersAndMarkers(map)
                        fetchTiles(map, onProgress)
                        finished(map)
                    }
                } catch (stopped: StoppedException) {
                    DownloadResult.Stopped(stopped.askAgainIn)
                } catch (none: FileUnavailableException) {
                    if (none.isMissing) {
                        DownloadResult.NotOffered
                    } else {
                        DownloadResult.Stopped(none.askAgainIn)
                    }
                } catch (_: RefusedFileException) {
                    DownloadResult.NotOffered
                } catch (_: NoRoomException) {
                    DownloadResult.NoRoom
                }
            }
        }

    /** Takes every offline map off the phone, and any part of one. */
    public suspend fun remove() {
        withContext(dispatcher) {
            changing.withLock {
                // Off the screen first, while its files are still there.
                mutableKept.value = null
                attempt { store.removeAll() }
            }
        }
    }

    private suspend fun checkRoom(map: OfflineMap) {
        val toCome = map.bytes - store.length(map, OfflineMapFiles.TILES)
        if (store.freeBytes() < toCome + ROOM_TO_SPARE_BYTES) throw NoRoomException()
    }

    /**
     * The map library draws nothing of a tile while a letter of it is missing. So the ranges that
     * are not fetched are kept too, empty: their letters are left out, and the streets are drawn.
     */
    private suspend fun fetchLettersAndMarkers(map: OfflineMap) {
        val style =
            files.latest(PublishedMapAddresses.styleUrl(BasemapStyle.Positron), ::readStyle)
        val sprite = style["sprite"]?.textOrNull() ?: throw StoppedException()
        for (ending in SPRITE_ENDINGS) {
            fetchSmall(map, OfflineMapFiles.SPRITE + ending, sprite + ending)
        }
        val glyphs = style["glyphs"]?.textOrNull() ?: throw StoppedException()
        for (stack in fontStacks()) {
            val fonts = stack.joinToString(",")
            for (from in 0..LAST_RANGE step LETTERS_IN_A_RANGE) {
                val range = "$from-${from + LETTERS_IN_A_RANGE - 1}"
                val path = OfflineMapFiles.GLYPHS.of(fonts, range)
                if (from in WANTED_RANGES) {
                    fetchSmall(map, path, glyphs.of(fonts.encodeURLPathPart(), range))
                } else {
                    keep(map, path, at = 0, ByteArray(0))
                }
            }
        }
    }

    private suspend fun fetchSmall(
        map: OfflineMap,
        path: String,
        url: String,
    ) {
        if (store.length(map, path) > 0) return
        val response = answerOf { client.get(url) { expectSuccess = false } }
        if (!response.status.isSuccess()) throw stoppedBy(response)
        keep(map, path, at = 0, answerOf { response.bodyAsBytes() })
    }

    private suspend fun fetchTiles(
        map: OfflineMap,
        onProgress: suspend (DownloadProgress) -> Unit,
    ) {
        val path = OfflineMapFiles.TILES
        val at = store.length(map, path).takeIf { it <= map.bytes } ?: 0
        onProgress(DownloadProgress(at, map.bytes))
        if (at == map.bytes) return
        val request =
            client.prepareGet(PublishedMapAddresses.offlineMapFileUrl(map.file)) {
                expectSuccess = false
                // From nought too, so that nothing on the way packs the file and changes its size.
                header(HttpHeaders.Range, "bytes=$at-")
            }
        answerOf {
            request.execute { response ->
                val startsAt =
                    when (response.status) {
                        HttpStatusCode.PartialContent -> at

                        // The whole of it, whatever was asked for.
                        HttpStatusCode.OK -> 0

                        else -> throw stoppedBy(response)
                    }
                keepAsItComes(map, response, startsAt, onProgress)
            }
        }
    }

    private suspend fun keepAsItComes(
        map: OfflineMap,
        response: HttpResponse,
        startsAt: Long,
        onProgress: suspend (DownloadProgress) -> Unit,
    ) {
        val channel = response.bodyAsChannel()
        val chunk = ByteArray(CHUNK_BYTES)
        var at = startsAt
        var isOver = false
        while (!isOver) {
            var filled = 0
            while (filled < chunk.size && !isOver) {
                val count = channel.readAvailable(chunk, filled, chunk.size - filled)
                if (count < 0) isOver = true else filled += count
            }
            keep(map, OfflineMapFiles.TILES, at, chunk.copyOf(filled))
            at += filled
            // More than there should be is not the file. It is found out as it is checked.
            isOver = isOver || at > map.bytes
            onProgress(DownloadProgress(minOf(at, map.bytes), map.bytes))
        }
        if (at < map.bytes) throw StoppedException()
    }

    private suspend fun finished(map: OfflineMap): DownloadResult {
        if (store.sha256(map, OfflineMapFiles.TILES) != map.sha256) {
            keep(map, OfflineMapFiles.TILES, at = 0, ByteArray(0))
            return DownloadResult.Broken
        }
        store.finish(map)
        mutableKept.value = store.kept()
        return DownloadResult.Done
    }

    private suspend fun keep(
        map: OfflineMap,
        path: String,
        at: Long,
        bytes: ByteArray,
    ) = attempt { store.write(map, path, at, bytes) }.getOrElse { throw NoRoomException(it) }
}

private fun String.of(
    fonts: String,
    range: String,
): String = replace("{fontstack}", fonts).replace("{range}", range)

private fun stoppedBy(response: HttpResponse): StoppedException {
    val isRefused = response.status == HttpStatusCode.TooManyRequests
    return StoppedException(
        askAgainIn =
            if (isRefused) {
                waitAfterRefusal(response.headers[HttpHeaders.RetryAfter])
            } else {
                null
            },
    )
}

/** What the server gives, or a download that stops for now, whatever it was that failed. */
private suspend fun <T> answerOf(block: suspend () -> T): T =
    attempt(block).getOrElse { error ->
        throw error as? StoppedException ?: error as? NoRoomException
            ?: StoppedException(cause = error)
    }
