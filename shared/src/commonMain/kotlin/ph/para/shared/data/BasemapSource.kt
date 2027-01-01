package ph.para.shared.data

import io.ktor.client.HttpClient
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import ph.para.shared.model.MapLandmark
import kotlin.time.TimeSource

/**
 * The one place that asks for what lies under the routes: the basemap's style, and the landmarks
 * named on it. The tiles themselves are the map library's to ask for, by the addresses in the style.
 *
 * @param client the app's own, with its platform's engine. Open for as long as this is used.
 * @param store where the copies are kept.
 * @param dispatcher what files are read on. Never the main thread's.
 * @param time what a refused file's wait is measured by.
 * @param onRefused a server answered that it is asked too much.
 */
public class BasemapSource(
    client: HttpClient,
    store: MapFileStore,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    time: TimeSource = TimeSource.Monotonic,
    onRefused: () -> Unit = {},
) {
    private val files = MapFiles(client, store, time, onRefused)

    /**
     * A style, as JSON: the server's, or the kept copy when the server gives none in time.
     *
     * @throws FileUnavailableException when neither is to be had.
     * @throws RefusedFileException when the file is not a style.
     */
    public suspend fun style(style: BasemapStyle): JsonObject =
        withContext(dispatcher) {
            files.latest(PublishedMapAddresses.styleUrl(style), ::readStyle)
        }

    /**
     * The landmarks: the site's, or the kept copy when the site gives none in time.
     *
     * @throws FileUnavailableException when neither is to be had. The map does without them.
     * @throws RefusedFileException when the file is another shape.
     */
    public suspend fun landmarks(): List<MapLandmark> =
        withContext(dispatcher) {
            files.latest(PublishedMapAddresses.LANDMARKS_URL, ::readMapLandmarks)
        }
}

internal fun readStyle(file: JsonObject): JsonObject {
    if (file["layers"] !is JsonArray || file["sources"] !is JsonObject) {
        throw UnreadableFileException("The basemap's style can't be read")
    }
    return file
}
