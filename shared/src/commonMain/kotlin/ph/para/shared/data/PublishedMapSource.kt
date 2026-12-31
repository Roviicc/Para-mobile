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
import kotlinx.coroutines.withTimeoutOrNull
import ph.para.shared.model.LineFile
import ph.para.shared.model.PublishedMap
import kotlin.time.Duration.Companion.seconds

/** What is known of how new a map on the phone is. */
public enum class Freshness {
    /** The copy kept from before, while the site is asked whether it changed. */
    Checking,

    /** The site's own, as it is now. */
    Fresh,

    /** The copy kept from before: the site gave no map, or none in time. Say so where it is shown. */
    NotRefreshed,
}

/** The published map, and how new it is. */
public data class LoadedMap(
    val map: PublishedMap,
    val freshness: Freshness,
)

/** The file did not come, and no copy of it is kept. Asking again may help. */
public class FileUnavailableException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)

/** How long the site has to answer before a kept copy is shown as not refreshed. */
private val ANSWER_WITHIN = 3.seconds

/**
 * The one place that asks for the published map, by its contract. It sends the address and the ETag
 * of the copy it holds, and nothing about the commuter.
 *
 * @param client the app's own, with its platform's engine. Open for as long as this is used.
 * @param store where the copies are kept. A new map is shown once it is written, so write promptly.
 * @param dispatcher what files are read on. Never the main thread's.
 */
public class PublishedMapSource(
    client: HttpClient,
    store: MapFileStore,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) {
    private val files = MapFiles(client, store)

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
            val notRefreshed = kept?.let { LoadedMap(it.value, Freshness.NotRefreshed) }
            if (kept != null) send(LoadedMap(kept.value, Freshness.Checking))
            var isCalledNotRefreshed = false
            val late =
                launch {
                    delay(ANSWER_WITHIN)
                    notRefreshed?.let {
                        isCalledNotRefreshed = true
                        send(it)
                    }
                }
            val answer = files.ask(url, kept, ::readIndexFile)
            // Finished with before the answer is sent, so it can never come after it.
            late.cancelAndJoin()
            when (answer) {
                is Answer.Fresh -> {
                    // Kept first: a screen that has what it wanted may stop listening.
                    answer.toKeep?.let { files.keep(url, it) }
                    send(LoadedMap(answer.value, Freshness.Fresh))
                }

                is Answer.None -> {
                    val copy = notRefreshed ?: throw unavailable(answer)
                    if (!isCalledNotRefreshed) send(copy)
                }
            }
        }.flowOn(dispatcher)

    /**
     * A direction's line file: the site's, or the kept copy when the site gives none in time.
     *
     * @throws FileUnavailableException when neither is to be had. The overview does until then.
     * @throws RefusedFileException when the file is not the direction's.
     */
    public suspend fun lineFile(directionId: String): LineFile =
        withContext(dispatcher) {
            val url = PublishedMapAddresses.lineUrl(directionId)
            val kept = files.kept(url) { readLineFile(it, directionId) }
            val ask = suspend { files.ask(url, kept) { readLineFile(it, directionId) } }
            val answer = if (kept == null) ask() else withTimeoutOrNull(ANSWER_WITHIN) { ask() }
            when (answer) {
                is Answer.Fresh -> {
                    answer.toKeep?.let { files.keep(url, it) }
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

    private fun unavailable(answer: Answer.None) =
        FileUnavailableException(answer.reason, answer.cause)
}
