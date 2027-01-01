package ph.para.shared.data

import io.ktor.client.HttpClient
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ph.para.shared.model.LineFile
import ph.para.shared.model.PublishedMap
import kotlin.time.Duration
import kotlin.time.Instant
import kotlin.time.TimeSource

/** What is known of how new a map on the phone is. */
public enum class Freshness {
    /** The copy kept from before, while the site is asked whether it changed. */
    Checking,

    /** The site's own, as it is now. */
    Fresh,

    /** The copy kept from before: the site gave no map, or none in time. Say so where it is shown. */
    NotRefreshed,
}

/**
 * The published map, and how new it is.
 *
 * @property checkedAt when the site last said that the copy kept is its newest. Null for a map that
 *   has just come from it, and when that is not known.
 */
public data class LoadedMap(
    val map: PublishedMap,
    val freshness: Freshness,
    val checkedAt: Instant? = null,
)

/**
 * The file did not come, and no copy of it is kept. Asking again may help.
 *
 * @property askAgainIn how long its server is to be left alone, as it was asked for too much. Asking
 *   sooner sends nothing. Null when the server did not say so.
 * @property isMissing the server answered, and has no such file.
 */
public class FileUnavailableException(
    message: String,
    cause: Throwable? = null,
    public val askAgainIn: Duration? = null,
    public val isMissing: Boolean = false,
) : Exception(message, cause)

/**
 * The one place that asks for the published map, by its contract. It sends the address and the ETag
 * of the copy it holds, and nothing about the commuter.
 *
 * @param client the app's own, with its platform's engine. Open for as long as this is used.
 * @param store where the copies are kept. A new map is shown once it is written, so write promptly.
 * @param dispatcher what files are read on. Never the main thread's.
 * @param time what a refused file's wait is measured by.
 * @param onRefused a server answered that it is asked too much. Not told by [refreshCopy].
 * @param onUnanswered [map] asked the site, and nothing answered: not even with an error. A
 *   signal too poor for a whole answer is none.
 */
public class PublishedMapSource(
    client: HttpClient,
    private val store: MapFileStore,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    time: TimeSource = TimeSource.Monotonic,
    onRefused: () -> Unit = {},
    private val onUnanswered: () -> Unit = {},
) {
    private val files = MapFiles(client, store, time, onRefused)

    /**
     * The map: the kept copy at once, when there is one, then how it stands with the site's. A slow
     * answer is still waited for after the copy is called not refreshed. Each collection asks once.
     *
     * Fails with a [RefusedFileException] for a file this build doesn't take, such as one for a
     * newer app ([MapTooNewException]): that is said as it is, whatever copy came before it. Fails
     * with a [FileUnavailableException] when nothing came and no copy is kept.
     */
    public fun map(): Flow<LoadedMap> =
        channelFlow {
            val url = PublishedMapAddresses.INDEX_URL
            val kept = files.kept(url, ::readIndexFile)
            val notRefreshed =
                kept?.let {
                    LoadedMap(
                        it.value,
                        Freshness.NotRefreshed,
                        it.checkedAt,
                    )
                }
            if (notRefreshed != null) send(notRefreshed.copy(freshness = Freshness.Checking))
            var isCalledNotRefreshed = false
            val late =
                launch {
                    delay(ANSWER_WITHIN)
                    notRefreshed?.let {
                        isCalledNotRefreshed = true
                        send(it)
                    }
                }
            val answer = files.ask(url, kept, read = ::readIndexFile)
            // Finished with before the answer is sent, so it can never come after it.
            late.cancelAndJoin()
            when (answer) {
                is Answer.Fresh -> {
                    // Kept first: a screen that has what it wanted may stop listening.
                    files.keep(url, answer)
                    send(LoadedMap(answer.value, Freshness.Fresh))
                }

                is Answer.None -> {
                    if (answer.status == null) onUnanswered()
                    val copy = notRefreshed ?: throw unavailable(answer)
                    if (!isCalledNotRefreshed) send(copy)
                }
            }
        }.flowOn(dispatcher)

    /**
     * Brings the copy kept of the map up to date, with no one waiting to see it. Nothing that goes
     * wrong replaces the copy.
     *
     * @return false when asking again later may help.
     */
    public suspend fun refreshCopy(): Boolean =
        withContext(dispatcher) { files.refresh(PublishedMapAddresses.INDEX_URL, ::readIndexFile) }

    /**
     * When the site last said that the copy kept is its newest, by the phone's clock. Null when that
     * is not known.
     */
    public suspend fun confirmedAt(): Instant? =
        store.read(PublishedMapAddresses.INDEX_URL)?.checkedAt

    /**
     * How long until the site may be asked for the map again, as it refused the last asking: nought
     * once the wait is over. Null when it did not. Collecting [map] sooner gives the kept copy and
     * sends nothing.
     */
    public fun mapRefusedFor(): Duration? = files.refusedFor(PublishedMapAddresses.INDEX_URL)

    /**
     * A direction's line file: the site's, or the kept copy when the site gives none in time.
     *
     * @throws FileUnavailableException when neither is to be had. The overview does until then.
     * @throws RefusedFileException when the file is not the direction's.
     */
    public suspend fun lineFile(directionId: String): LineFile =
        withContext(dispatcher) {
            files.latest(PublishedMapAddresses.lineUrl(directionId)) {
                readLineFile(it, directionId)
            }
        }
}
