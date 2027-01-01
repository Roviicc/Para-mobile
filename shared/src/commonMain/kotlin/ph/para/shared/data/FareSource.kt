package ph.para.shared.data

import io.ktor.client.HttpClient
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.serialization.json.JsonObject
import ph.para.shared.domain.FareTables
import ph.para.shared.domain.Fares
import ph.para.shared.domain.NoFareTables
import kotlin.concurrent.Volatile
import kotlin.time.Duration
import kotlin.time.TimeSource

/**
 * The one place that asks for what a ride costs.
 *
 * @param client the app's own, with its platform's engine. Open for as long as this is used.
 * @param store where the last good copy is kept.
 * @param shipped the text of the copy inside the app, for a phone that has not reached the network
 *   yet. Any good copy that was fetched wins over it, after an update of the app too.
 * @param dispatcher what files are read on. Never the main thread's.
 * @param time what a refused file's wait is measured by.
 */
public class FareSource(
    client: HttpClient,
    store: MapFileStore,
    private val shipped: suspend () -> String,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    time: TimeSource = TimeSource.Monotonic,
) {
    private val files = MapFiles(client, store, time)

    /** The newest the site gave, for a phone too full to keep it: its copy may be older than this. */
    @Volatile
    private var fetched: Kept<FareTables>? = null

    /**
     * The best the phone holds at once, then the site's when that is another. Each collection asks
     * once, and none fails: a file that does not come or is refused, one for a newer app too,
     * leaves the copy in use. A few days old, it is nearer the truth than no fare.
     */
    public fun fares(): Flow<Fares> =
        flow {
            val url = PublishedMapAddresses.FARES_URL
            val held = fetched ?: files.kept(url, ::readFareFile)
            emit(Fares(held?.value ?: shippedTables()))
            val answer =
                try {
                    files.ask(url, held, ::readFareFile)
                } catch (_: RefusedFileException) {
                    return@flow
                }
            if (answer !is Answer.Fresh) return@flow
            fetched = Kept(answer.value, answer.toKeep?.etag ?: held?.etag)
            files.keep(url, answer)
            if (answer.toKeep != null) emit(Fares(answer.value))
        }.flowOn(dispatcher)

    /**
     * Asks for the fares with no one waiting to see them, and keeps any new ones.
     *
     * @return false when the site gave nothing, and asking again later may help.
     */
    public suspend fun refreshCopy(): Boolean {
        fares().collect()
        return hasAnswered
    }

    /** How long until the site may be asked again, as it refused the last asking, or null. */
    public fun refusedFor(): Duration? = files.refusedFor(PublishedMapAddresses.FARES_URL)

    /** A build whose own copy is broken still shows the map. A test keeps it from shipping. */
    private suspend fun shippedTables(): FareTables {
        val file = attempt { shipped() }.getOrNull()?.let(::jsonOrNull) as? JsonObject
        return try {
            file?.let(::readFareFile) ?: NoFareTables
        } catch (_: RefusedFileException) {
            NoFareTables
        }
    }
}
