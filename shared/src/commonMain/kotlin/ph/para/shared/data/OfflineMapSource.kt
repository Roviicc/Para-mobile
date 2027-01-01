package ph.para.shared.data

import io.ktor.client.HttpClient
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.concurrent.Volatile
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

    /** The phone hasn't the room. What had come is given up, to leave it some. */
    public data object NoRoom : DownloadResult

    /**
     * All of it came, and it is not what the server said it would be. None of it is kept. Not to be
     * downloaded again by itself: that would be all of it each time, for as long as the server is
     * wrong.
     */
    public data object Broken : DownloadResult
}

/** How much of the map has come, in bytes. */
public data class DownloadProgress(
    val doneBytes: Long,
    val totalBytes: Long,
)

/**
 * The one place that asks for the whole of Metro Manila's map, for use with no signal. It is one
 * file, never tile by tile, which would take thousands of requests of a server that allows a few
 * hundred a minute to an address that many phones share.
 *
 * @param client the app's own, with its platform's engine. Open for as long as this is used.
 * @param files where the description's copy is kept.
 * @param store where the maps are kept.
 * @param fontStacks the letters the app's own map layers are set in, as a style names them.
 * @param onRefused a server answered that it is asked too much, in the background too.
 */
@Suppress("LongParameterList") // Each is a part that the app supplies, and three have defaults.
public class OfflineMapSource(
    client: HttpClient,
    files: MapFileStore,
    store: OfflineMapStore,
    fontStacks: suspend () -> Set<List<String>>,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    time: TimeSource = TimeSource.Monotonic,
    onRefused: () -> Unit = {},
) {
    private val files = MapFiles(client, files, time, onRefused)
    private val store = SaidStore(store)
    private val download = OfflineMapDownload(client, this.files, this.store, fontStacks)

    /** One at a time: the commuter's own, or the monthly one. */
    private val changing = Mutex()
    private val mutableKept = MutableStateFlow<KeptOfflineMap?>(null)

    /** The map to draw with no signal, or null while there is none. [load] reads it at first. */
    public val kept: StateFlow<KeptOfflineMap?> = mutableKept.asStateFlow()

    @Volatile
    private var isLoaded = false

    /**
     * Reads what the phone holds, before any map is drawn. So it is also when a map that a newer
     * one replaced can go. Again does nothing, and waits for no download.
     */
    public suspend fun load() {
        if (isLoaded) return
        withContext(dispatcher) {
            changing.withLock {
                if (isLoaded) return@withLock
                attempt { store.removeReplaced() }
                mutableKept.value = attempt { keptWithLetters() }.getOrNull()
                isLoaded = true
            }
        }
    }

    /**
     * Whether the phone held a map at the start that lacks the letters of an updated app. It is not
     * [kept] then, and a download of it is small.
     */
    @Volatile
    public var lacksLetters: Boolean = false
        private set

    /**
     * One without the letters of an updated app is as good as none: the server's map is drawn, and a
     * download fetches the letters alone, as its tiles are here.
     */
    private suspend fun keptWithLetters(): KeptOfflineMap? =
        store.kept()?.takeIf { download.hasLetters(it.map).also { has -> lacksLetters = !has } }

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
     * Downloads the map the server has now, or finishes the one that was begun before. Nothing is
     * asked for but its description when that map is already here. The one in use stays until the
     * next is whole and checked.
     *
     * @param onProgress told at the start, and as each part is kept.
     */
    public suspend fun download(onProgress: suspend (DownloadProgress) -> Unit): DownloadResult =
        withContext(dispatcher) {
            changing.withLock {
                try {
                    finishStarted(onProgress) ?: downloadOffered(onProgress)
                } catch (stopped: StoppedException) {
                    DownloadResult.Stopped(stopped.askAgainIn)
                } catch (_: GoneException) {
                    // What the server offers and what it holds don't agree yet.
                    DownloadResult.Stopped()
                } catch (_: StorageException) {
                    // A full phone is not left fuller, with a part that nobody can see.
                    attempt { store.removeUnfinished(except = null) }
                    DownloadResult.NoRoom
                }
            }
        }

    /**
     * Goes on with the build that was begun, also when the server offers a newer one by now: most of
     * it may be here. The newer one then comes with the next download, the monthly one at the
     * latest. Null when none was, or when the server no longer has it.
     */
    private suspend fun finishStarted(
        onProgress: suspend (DownloadProgress) -> Unit,
    ): DownloadResult? {
        val started = store.started()?.takeIf { store.length(it, OfflineMapFiles.TILES) > 0 }
        return try {
            started?.let { download(it, onProgress) }
        } catch (_: GoneException) {
            store.removeUnfinished(except = null)
            null
        }
    }

    private suspend fun downloadOffered(
        onProgress: suspend (DownloadProgress) -> Unit,
    ): DownloadResult {
        val url = PublishedMapAddresses.OFFLINE_MAP_URL
        // What the server says now. Its copy on the phone is no answer: it may be the very map kept.
        val answer =
            files.askQuietly(
                url,
                files.kept(url, ::readOfflineMap),
                read = ::readOfflineMap,
            )
        return when {
            answer is Answer.Fresh -> {
                download(answer.value, onProgress)
            }

            answer is Answer.None && answer.canBeAskedAgain -> {
                DownloadResult.Stopped(
                    answer.askAgainIn,
                )
            }

            else -> {
                DownloadResult.NotOffered
            }
        }
    }

    private suspend fun download(
        map: OfflineMap,
        onProgress: suspend (DownloadProgress) -> Unit,
    ): DownloadResult {
        if (kept.value?.map?.sha256 == map.sha256) return DownloadResult.Done
        if (!download.isWhole(map, onProgress)) return DownloadResult.Broken
        // Both or neither, or the phone would hold a map that the app knows nothing of.
        withContext(NonCancellable) {
            store.finish(map)
            mutableKept.value = store.kept()
            lacksLetters = false
        }
        return DownloadResult.Done
    }

    /**
     * Takes every offline map off the phone, and any part of one. It waits for a download to end, so
     * stop that first.
     */
    public suspend fun remove() {
        withContext(dispatcher) {
            changing.withLock {
                // Off the screen first, while its files are still there.
                mutableKept.value = null
                lacksLetters = false
                attempt { store.removeAll() }
            }
        }
    }
}

private val Answer.None.canBeAskedAgain: Boolean
    get() = !isMissing && cause !is RefusedFileException
