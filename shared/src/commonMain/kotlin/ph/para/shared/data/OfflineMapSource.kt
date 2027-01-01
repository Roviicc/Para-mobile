package ph.para.shared.data

import io.ktor.client.HttpClient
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
    client: HttpClient,
    files: MapFileStore,
    private val store: OfflineMapStore,
    fontStacks: suspend () -> Set<List<String>>,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    time: TimeSource = TimeSource.Monotonic,
) {
    private val files = MapFiles(client, files, time)
    private val download = OfflineMapDownload(client, this.files, store, fontStacks)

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
                    when {
                        kept.value?.map?.sha256 == map.sha256 -> {
                            DownloadResult.Done
                        }

                        download.isWhole(map, onProgress) -> {
                            store.finish(map)
                            mutableKept.value = store.kept()
                            DownloadResult.Done
                        }

                        else -> {
                            DownloadResult.Broken
                        }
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
}
