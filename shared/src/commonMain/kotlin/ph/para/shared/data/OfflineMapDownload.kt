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
import kotlinx.serialization.json.JsonObject
import kotlin.time.Duration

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
internal class StoppedException(
    val askAgainIn: Duration? = null,
    cause: Throwable? = null,
) : Exception("The download stopped", cause)

/** The phone could not keep a part of it, or read it again, which a full one can't. */
internal class StorageException(
    cause: Throwable? = null,
) : Exception("The phone has no room for the map", cause)

/** A store whose every failure is a [StorageException], so that it is not taken for the server's. */
internal class SaidStore(
    private val store: OfflineMapStore,
) : OfflineMapStore {
    override suspend fun kept() = said { store.kept() }

    override suspend fun length(
        map: OfflineMap,
        path: String,
    ) = said { store.length(map, path) }

    override suspend fun write(
        map: OfflineMap,
        path: String,
        at: Long,
        bytes: ByteArray,
    ) = said { store.write(map, path, at, bytes) }

    override suspend fun writeWhole(
        map: OfflineMap,
        path: String,
        bytes: ByteArray,
    ) = said { store.writeWhole(map, path, bytes) }

    override suspend fun sha256(
        map: OfflineMap,
        path: String,
    ) = said { store.sha256(map, path) }

    override suspend fun freeBytes() = said { store.freeBytes() }

    override suspend fun finish(map: OfflineMap) = said { store.finish(map) }

    override suspend fun removeReplaced() = said { store.removeReplaced() }

    override suspend fun removeUnfinished(except: OfflineMap) =
        said { store.removeUnfinished(except) }

    override suspend fun removeAll() = said { store.removeAll() }

    private suspend fun <T> said(block: suspend () -> T): T =
        attempt(block).getOrElse { throw StorageException(it) }
}

/** One download of one map, each part kept as it comes, so that the next can go on from there. */
internal class OfflineMapDownload(
    private val client: HttpClient,
    private val files: MapFiles,
    private val store: OfflineMapStore,
    private val fontStacks: suspend () -> Set<List<String>>,
) {
    /**
     * Fetches what is still to come of a map, and checks it.
     *
     * @return false when it is not what the server said it would be. None of its tiles are kept then.
     * @throws StoppedException when it can go on later.
     * @throws StorageException when the phone can't hold it.
     */
    suspend fun isWhole(
        map: OfflineMap,
        onProgress: suspend (DownloadProgress) -> Unit,
    ): Boolean {
        store.removeUnfinished(except = map)
        store.checkRoomFor(map)
        // They come first, so once a tile is here they all are.
        if (store.length(map, OfflineMapFiles.TILES) == 0L) fetchLettersAndMarkers(map)
        fetchTiles(map, onProgress)
        val isWhole = store.sha256(map, OfflineMapFiles.TILES) == map.sha256
        if (!isWhole) startOver(map)
        return isWhole
    }

    /**
     * The map library draws nothing of a tile while a letter of it is missing. So the ranges that
     * are not fetched are kept too, empty: their letters are left out, and the streets are drawn.
     */
    private suspend fun fetchLettersAndMarkers(map: OfflineMap) {
        val style = style()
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
                    store.writeWhole(map, path, ByteArray(0))
                }
            }
        }
    }

    /**
     * Asked for and not kept. The copy of it that the map draws from names the tiles a commuter has
     * looked at, and a new one would name others.
     */
    private suspend fun style(): JsonObject {
        val url = PublishedMapAddresses.styleUrl(BasemapStyle.Positron)
        return when (val answer = files.askQuietly(url, kept = null, ::readStyle)) {
            is Answer.Fresh -> answer.value
            is Answer.None -> throw StoppedException(answer.askAgainIn, answer.cause)
        }
    }

    private suspend fun fetchSmall(
        map: OfflineMap,
        path: String,
        url: String,
    ) {
        if (store.length(map, path) > 0) return
        checkRefusal(url)
        val response = answerOf { client.get(url) { expectSuccess = false } }
        if (!response.status.isSuccess()) throw stoppedBy(url, response)
        store.writeWhole(map, path, answerOf { response.bodyAsBytes() })
    }

    private suspend fun fetchTiles(
        map: OfflineMap,
        onProgress: suspend (DownloadProgress) -> Unit,
    ) {
        val path = OfflineMapFiles.TILES
        val at = store.length(map, path).takeIf { it <= map.bytes } ?: 0
        onProgress(DownloadProgress(at, map.bytes))
        if (at == map.bytes) return
        val url = PublishedMapAddresses.offlineMapFileUrl(map.file)
        checkRefusal(url)
        val request =
            client.prepareGet(url) {
                expectSuccess = false
                // From nought too, so that nothing on the way packs the file and changes its size.
                header(HttpHeaders.Range, "bytes=$at-")
            }
        answerOf {
            request.execute { response ->
                keepAsItComes(map, response, startOf(url, response, map, at), onProgress)
            }
        }
    }

    /** Where in the file an answer starts. What came before is not given up for a wrong one. */
    private suspend fun startOf(
        url: String,
        response: HttpResponse,
        map: OfflineMap,
        askedFrom: Long,
    ): Long {
        val said = response.headers[HttpHeaders.ContentRange]
        val length = response.headers[HttpHeaders.ContentLength]?.toLongOrNull()
        val isThePart = said == null || said.startsWith("bytes $askedFrom-")
        // The whole of it, whatever was asked for. A page that says all is well is no map.
        val isTheWhole = length == null || length == map.bytes
        return when {
            response.status == HttpStatusCode.PartialContent && isThePart -> {
                askedFrom
            }

            response.status == HttpStatusCode.OK && isTheWhole -> {
                0
            }

            else -> {
                // The server's file ends before what is here, so what is here is not of it.
                if (response.status == HttpStatusCode.RequestedRangeNotSatisfiable) startOver(map)
                throw stoppedBy(url, response)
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
            store.write(map, OfflineMapFiles.TILES, at, chunk.copyOf(filled))
            at += filled
            // More than there should be is not the file. It is found out as it is checked.
            isOver = isOver || at > map.bytes
            onProgress(DownloadProgress(minOf(at, map.bytes), map.bytes))
        }
        if (at < map.bytes) throw StoppedException()
    }

    private suspend fun startOver(map: OfflineMap) =
        store.write(map, OfflineMapFiles.TILES, at = 0, ByteArray(0))

    /** A file its server refused is left alone until the wait is over, whoever wants it. */
    private fun checkRefusal(url: String) {
        val wait = files.refusals.waitFor(url) ?: return
        if (wait.isPositive()) throw StoppedException(wait)
    }

    private fun stoppedBy(
        url: String,
        response: HttpResponse,
    ): StoppedException {
        val isRefused = response.status == HttpStatusCode.TooManyRequests
        if (isRefused) files.refusals.add(url, response.headers[HttpHeaders.RetryAfter])
        return StoppedException(files.refusals.waitFor(url).takeIf { isRefused })
    }
}

private suspend fun OfflineMapStore.checkRoomFor(map: OfflineMap) {
    val toCome = map.bytes - length(map, OfflineMapFiles.TILES)
    if (freeBytes() < toCome + ROOM_TO_SPARE_BYTES) throw StorageException()
}

private fun String.of(
    fonts: String,
    range: String,
): String = replace("{fontstack}", fonts).replace("{range}", range)

/** What the server gives, or a download that stops for now, whatever it was that failed. */
private suspend fun <T> answerOf(block: suspend () -> T): T =
    attempt(block).getOrElse { error ->
        throw error as? StoppedException ?: error as? StorageException
            ?: StoppedException(cause = error)
    }
