package ph.para.shared.data

import io.ktor.client.HttpClient
import io.ktor.client.plugins.expectSuccess
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonObject
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlin.time.TimeSource

/** How long the site has to answer before a kept copy is used in its place. */
internal val ANSWER_WITHIN = 3.seconds

/** A file's copy on the phone, read. */
internal class Kept<T>(
    val value: T,
    etag: String?,
    val checkedAt: Instant? = null,
) {
    /** Null for one that can't be sent back. */
    val etag: String? = etag?.takeIf(::canBeSent)
}

/** What came of asking for a file. */
internal sealed interface Answer<out T> {
    /**
     * The file as it is now.
     *
     * @property toKeep what to keep of it, or null when the copy kept is the same.
     */
    class Fresh<T>(
        val value: T,
        val toKeep: KeptFile?,
    ) : Answer<T>

    /**
     * No network, a server's error, a page in place of the file, or a server asked too often.
     *
     * @property askAgainIn how long a server that refused is left alone. Null when none did.
     * @property status what the server answered. Null when nothing did, or not to the end.
     */
    class None(
        val reason: String,
        val cause: Throwable? = null,
        val askAgainIn: Duration? = null,
        val status: HttpStatusCode? = null,
    ) : Answer<Nothing> {
        /** The server says that it has no such file. */
        val isMissing: Boolean get() = status == HttpStatusCode.NotFound

        /** Asking again can't help: only an update of the app reads the file. */
        val isForANewerApp: Boolean get() = cause is MapTooNewException
    }
}

/**
 * Asks for one published file at a time, and keeps the last good copy of each.
 *
 * @param onRefused a server answered that it is asked too much. Not told where nobody awaits the file.
 */
internal class MapFiles(
    private val client: HttpClient,
    private val store: MapFileStore,
    time: TimeSource,
    val onRefused: () -> Unit,
) {
    /** Shared with whoever asks the same servers for a file that is not kept here. */
    val refusals = Refusals(time)

    /**
     * How long a file is not to be asked for, as its server refused the last asking: nought once
     * the wait is over. Null when it did not.
     */
    fun refusedFor(url: String): Duration? = refusals.waitFor(url)

    /** The copy kept of a file. Null when there is none, or this build can't read it. */
    suspend fun <T> kept(
        url: String,
        read: (JsonObject) -> T,
    ): Kept<T>? {
        val file = attempt { store.read(url) }.getOrNull()
        val json = file?.text?.let(::jsonOrNull) as? JsonObject ?: return null
        return try {
            Kept(read(json), file.etag, file.checkedAt)
        } catch (_: RefusedFileException) {
            // Kept by a build that read another shape: as good as none.
            null
        }
    }

    /**
     * Asks whether the file changed since `kept`. One its server has refused is not asked for until
     * its wait is over, whoever wants it.
     *
     * @param isAwaited someone is waiting for it, as no one is in the background.
     * @throws RefusedFileException when it is JSON, but not a file this build takes.
     */
    suspend fun <T> ask(
        url: String,
        kept: Kept<T>?,
        isAwaited: Boolean = true,
        read: (JsonObject) -> T,
    ): Answer<T> {
        val before = refusals.of(url)
        val wait = refusedFor(url)
        return if (wait != null && wait.isPositive()) {
            refused(url, wait)
        } else {
            attempt { request(url, kept?.etag) }
                .also { refusals.remove(url, before) }
                .onSuccess { if (isAwaited && it.isRefusal) onRefused() }
                .map { answerFrom(it, url, kept, read) }
                .getOrElse { Answer.None("$url did not answer", it) }
        }
    }

    private fun <T> answerFrom(
        response: Response,
        url: String,
        kept: Kept<T>?,
        read: (JsonObject) -> T,
    ): Answer<T> =
        when {
            response.status == HttpStatusCode.NotModified && kept != null -> {
                Answer.Fresh(kept.value, toKeep = null)
            }

            response.status == HttpStatusCode.OK -> {
                fresh(url, response, read)
            }

            response.isRefusal -> {
                refusals.add(url, response.retryAfter)
                refused(url, refusedFor(url))
            }

            else -> {
                Answer.None(
                    "$url answered ${response.status}",
                    status = response.status,
                )
            }
        }

    /**
     * The file as it is now, or the kept copy when there is no answer in time.
     *
     * @throws FileUnavailableException when neither is to be had.
     * @throws RefusedFileException when it is JSON, but not a file this build takes.
     */
    suspend fun <T> latest(
        url: String,
        read: (JsonObject) -> T,
    ): T {
        val kept = kept(url, read)
        val answer =
            if (kept == null) {
                ask(url, null, read = read)
            } else {
                // A refusal slower than this is not heard, and the next to want the file asks.
                withTimeoutOrNull(ANSWER_WITHIN) { ask(url, kept, read = read) }
            }
        return when (answer) {
            is Answer.Fresh -> {
                keep(url, answer)
                answer.value
            }

            is Answer.None -> {
                kept?.value ?: throw unavailable(answer)
            }

            null -> {
                checkNotNull(kept).value
            }
        }
    }

    /**
     * Keeps what the server gave in place of the copy before, or notes that the copy is still its
     * newest. A phone that can't, such as a full one, goes on.
     *
     * @return whether it could.
     */
    suspend fun keep(
        url: String,
        answer: Answer.Fresh<*>,
    ): Boolean =
        attempt { answer.toKeep?.let { store.write(url, it) } ?: store.markChecked(url) }.isSuccess

    /**
     * Brings the copy kept of a file up to date, with no one waiting to see it. A file this build
     * does not take is left alone, and the copy with it.
     *
     * @return false when the copy may be brought up to date by asking again later. A file for a
     *   newer app can't be.
     */
    suspend fun <T> refresh(
        url: String,
        read: (JsonObject) -> T,
    ): Boolean =
        when (val answer = askQuietly(url, kept(url, read), isAwaited = false, read)) {
            is Answer.Fresh -> keep(url, answer)
            is Answer.None -> answer.isForANewerApp
        }

    /** As [ask], for when no one is waiting: a file this build does not take is no answer. */
    suspend fun <T> askQuietly(
        url: String,
        kept: Kept<T>?,
        isAwaited: Boolean = true,
        read: (JsonObject) -> T,
    ): Answer<T> =
        try {
            ask(url, kept, isAwaited, read)
        } catch (refused: RefusedFileException) {
            Answer.None("$url can't be taken", refused, status = HttpStatusCode.OK)
        }

    private class Response(
        val status: HttpStatusCode,
        val file: KeptFile,
        val retryAfter: String?,
    ) {
        val isRefusal: Boolean get() = status == HttpStatusCode.TooManyRequests
    }

    private suspend fun request(
        url: String,
        etag: String?,
    ): Response {
        val response =
            client.get(url) {
                // Any status is an answer here, whatever the app's client is set to.
                expectSuccess = false
                etag?.let { header(HttpHeaders.IfNoneMatch, it) }
            }
        val file = KeptFile(response.bodyAsText(), response.headers[HttpHeaders.ETag])
        return Response(response.status, file, response.headers[HttpHeaders.RetryAfter])
    }

    private fun <T> fresh(
        url: String,
        response: Response,
        read: (JsonObject) -> T,
    ): Answer<T> {
        val json =
            jsonOrNull(response.file.text)
                ?: return Answer.None("$url answered with no JSON", status = response.status)
        if (json !is JsonObject) throw UnreadableFileException("$url is not a published file")
        return Answer.Fresh(read(json), toKeep = response.file)
    }
}

private fun refused(
    url: String,
    askAgainIn: Duration?,
) = Answer.None(
    "$url is asked for too often",
    askAgainIn = askAgainIn,
    status = HttpStatusCode.TooManyRequests,
)

/** Whether a header can hold the ETag. One it can't would fail each time, and never be replaced. */
internal fun canBeSent(etag: String): Boolean = etag.all { it in ' '..'~' }

/**
 * What `block` gives, or whatever it failed with but a cancellation. An engine fails in ways of its
 * own on each platform, and for an answer it can't make sense of. None may cost a commuter the map
 * the phone already holds.
 */
@Suppress("TooGenericExceptionCaught") // There is no list of what an engine or a store may throw.
internal suspend fun <T> attempt(block: suspend () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(error)
    }

internal fun unavailable(answer: Answer.None) =
    FileUnavailableException(answer.reason, answer.cause, answer.askAgainIn, answer.isMissing)
