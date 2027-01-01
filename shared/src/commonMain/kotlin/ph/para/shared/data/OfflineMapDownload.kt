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
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.readAvailable
import kotlinx.serialization.json.JsonObject
import kotlin.time.Duration

/** How much is asked for and kept at a time. A download cut short loses no more than this. */
private const val CHUNK_BYTES = 256 * 1024

/** What has to be left over, or the phone itself suffers. */
private const val ROOM_TO_SPARE_BYTES = 20L * 1024 * 1024

/** Each letter file holds this many, and the last of all starts here. */
private const val LETTERS_IN_A_RANGE = 256
private const val LAST_RANGE = 0xFF00
private const val LAST_TO_COME = "0-255"

/** The letters names here are written in: Latin with its accents, dashes and quotes, and ordinals. */
private val WANTED_RANGES = setOf(0x0000, 0x0100, 0x1E00, 0x2000, 0x2100)

/** Where a part starts, and how large the whole of it is: `bytes 10-99/100`. */
private val PART = Regex("bytes ([0-9]+)-[0-9]+/([0-9]+|[*])")

private val SPRITE_ENDINGS = listOf(".json", ".png", "@2x.json", "@2x.png")

/** Ends a download that can go on later. */
internal class StoppedException(
    val askAgainIn: Duration? = null,
    cause: Throwable? = null,
) : Exception("The download stopped", cause)

/** What the server has is not what it says it has. Asking again would bring the same. */
internal class BrokenException : Exception("The server's file is of another size")

/** The phone could not keep a part of it, or read it again, which a full one can't. */
internal class StorageException(
    cause: Throwable? = null,
) : Exception("The phone has no room for the map", cause)

/** The server no longer has the file. What came of it can't be finished. */
internal class GoneException : Exception("The server no longer has the file")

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

    override suspend fun readWhole(
        map: OfflineMap,
        path: String,
    ) = said { store.readWhole(map, path) }

    override suspend fun start(map: OfflineMap) = said { store.start(map) }

    override suspend fun started() = said { store.started() }

    override suspend fun sha256(
        map: OfflineMap,
        path: String,
    ) = said { store.sha256(map, path) }

    override suspend fun freeBytes() = said { store.freeBytes() }

    override suspend fun finish(map: OfflineMap) = said { store.finish(map) }

    override suspend fun removeReplaced() = said { store.removeReplaced() }

    override suspend fun removeUnfinished(except: OfflineMap?) =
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
     * @throws GoneException when it never can.
     * @throws StorageException when the phone can't hold it.
     */
    suspend fun isWhole(
        map: OfflineMap,
        onProgress: suspend (DownloadProgress) -> Unit,
    ): Boolean {
        store.removeUnfinished(except = map)
        store.checkRoomFor(map)
        store.start(map)
        if (!hasLetters(map)) fetchLettersAndMarkers(map)
        val isWhole =
            try {
                fetchTiles(map, onProgress)
                store.sha256(map, OfflineMapFiles.TILES) == map.sha256
            } catch (_: BrokenException) {
                false
            }
        if (!isWhole) store.startOver(map)
        return isWhole
    }

    /**
     * Whether a map has every letter that the app's words are set in. An update of the app may set
     * them in another font, and the map library would then draw nothing of the tiles that use it.
     */
    suspend fun hasLetters(map: OfflineMap): Boolean =
        fontStacks().all { store.hasLetters(map, it) }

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
            for (from in LAST_RANGE downTo 0 step LETTERS_IN_A_RANGE) {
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
        return when (val answer = files.askQuietly(url, kept = null, read = ::readStyle)) {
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
        val etag =
            store
                .readWhole(
                    map,
                    OfflineMapFiles.TILES_ETAG,
                )?.decodeToString()
                ?.ifEmpty { null }
        val request =
            client.prepareGet(url) {
                expectSuccess = false
                // From nought too, so that nothing on the way packs the file and changes its size.
                header(HttpHeaders.Range, "bytes=$at-")
                // Should it be another file by now, the whole of that one comes in its place.
                if (at > 0) etag?.let { header(HttpHeaders.IfRange, it) }
            }
        answerOf {
            request.execute { response ->
                val startsAt = startOf(url, response, map, at, etag)
                if (startsAt == 0L) {
                    // The old part goes first, or a phone that stops here would join two files.
                    store.startOver(map)
                    store.keepETag(map, response.headers[HttpHeaders.ETag])
                }
                keepAsItComes(map, response, startsAt, onProgress)
            }
        }
    }

    /** Where in the file an answer starts. What came before is not given up for a wrong one. */
    private fun startOf(
        url: String,
        response: HttpResponse,
        map: OfflineMap,
        askedFrom: Long,
        askedBy: String?,
    ): Long {
        val said = TilesAnswer(response)
        said.failure(map, askedBy)?.let { throw it }
        return when {
            said.isPartFrom(askedFrom) -> askedFrom
            said.isTheWhole(map) -> 0
            else -> throw stoppedBy(url, response)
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
        var hasMore = true
        // More than there should be is not the file. It is found out as it is checked.
        while (hasMore && at <= map.bytes) {
            val read = channel.fill(chunk)
            // What came before the signal dropped is kept too, or a poor one would get nowhere.
            store.write(map, OfflineMapFiles.TILES, at, chunk.copyOf(read.bytes))
            at += read.bytes
            onProgress(DownloadProgress(minOf(at, map.bytes), map.bytes))
            hasMore = !read.isLast
        }
        if (at < map.bytes) throw StoppedException()
    }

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
        if (isRefused) {
            files.refusals.add(url, response.headers[HttpHeaders.RetryAfter])
            files.onRefused()
        }
        return StoppedException(files.refusals.waitFor(url).takeIf { isRefused })
    }
}

private suspend fun OfflineMapStore.hasLetters(
    map: OfflineMap,
    stack: List<String>,
): Boolean {
    // The last of a stack to be fetched, so once it is here they all are.
    val last = OfflineMapFiles.GLYPHS.of(stack.joinToString(","), LAST_TO_COME)
    return length(map, last) > 0
}

/** Whether an ETag names a file to the byte, and can be asked by. A weak one may stand for two. */
private fun isExact(etag: String): Boolean = etag.startsWith('"') && canBeSent(etag)

private suspend fun OfflineMapStore.keepETag(
    map: OfflineMap,
    etag: String?,
) {
    val exact = etag?.takeIf(::isExact).orEmpty()
    writeWhole(map, OfflineMapFiles.TILES_ETAG, exact.encodeToByteArray())
}

private suspend fun OfflineMapStore.startOver(map: OfflineMap) =
    write(map, OfflineMapFiles.TILES, at = 0, ByteArray(0))

/** What the server says of the tiles' file as it answers, before any of it is read. */
private class TilesAnswer(
    private val response: HttpResponse,
) {
    private val part = PART.matchEntire(response.headers[HttpHeaders.ContentRange].orEmpty())
    private val from = part?.groupValues?.get(1)?.toLongOrNull()
    private val size = part?.groupValues?.get(2)?.toLongOrNull()
    private val length = response.headers[HttpHeaders.ContentLength]?.toLongOrNull()
    private val etag = response.headers[HttpHeaders.ETag]?.takeIf(::isExact)

    fun isPartFrom(askedFrom: Long): Boolean =
        response.status == HttpStatusCode.PartialContent && from == askedFrom

    /** Nothing else says how long it is, and a page that says all is well is no map. */
    fun isTheWhole(map: OfflineMap): Boolean =
        response.status == HttpStatusCode.OK && length == map.bytes

    /** Why the file can't be had as it was described, or null when nothing says so. */
    fun failure(
        map: OfflineMap,
        askedBy: String?,
    ): Exception? =
        when {
            // It ends before what is asked for.
            response.status == HttpStatusCode.RequestedRangeNotSatisfiable -> BrokenException()

            size != null && size != map.bytes -> BrokenException()

            response.status == HttpStatusCode.NotFound -> GoneException()

            isAnotherFile(map, askedBy) -> GoneException()

            else -> null
        }

    /** Under the same name, and neither the file that was begun nor of its size. */
    private fun isAnotherFile(
        map: OfflineMap,
        askedBy: String?,
    ): Boolean =
        response.status == HttpStatusCode.OK &&
            length != map.bytes &&
            askedBy != null &&
            etag.let { it != null && it != askedBy }
}

private class Filled(
    val bytes: Int,
    val isLast: Boolean,
)

/** As much as comes, up to a whole chunk. The last is where the answer ends, or breaks off. */
private suspend fun ByteReadChannel.fill(chunk: ByteArray): Filled {
    var filled = 0
    while (filled < chunk.size) {
        val count = attempt { readAvailable(chunk, filled, chunk.size - filled) }.getOrDefault(-1)
        if (count < 0) return Filled(filled, isLast = true)
        filled += count
    }
    return Filled(filled, isLast = false)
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
        throw when (error) {
            is StoppedException, is StorageException, is BrokenException, is GoneException -> error
            else -> StoppedException(cause = error)
        }
    }
