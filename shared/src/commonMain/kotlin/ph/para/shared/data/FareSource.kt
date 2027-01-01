package ph.para.shared.data

import io.ktor.client.HttpClient
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import ph.para.shared.domain.FareTables
import ph.para.shared.domain.Fares
import ph.para.shared.domain.NoFareTables
import kotlin.concurrent.Volatile
import kotlin.time.Duration
import kotlin.time.TimeSource

private const val URL = PublishedMapAddresses.FARES_URL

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
            val held = held()
            emit(Fares(held?.value ?: shippedTables()))
            // The same fares again when there is nothing newer, which changes nothing shown.
            if (askSite(held)) fetched?.let { emit(Fares(it.value)) }
        }.flowOn(dispatcher)

    /**
     * Brings the copy kept of the fares up to date, with no one waiting to see it. Nothing that
     * goes wrong replaces the copy.
     *
     * @return false when the site gave nothing, and asking again later may help.
     */
    public suspend fun refreshCopy(): Boolean = withContext(dispatcher) { askSite(held()) }

    private suspend fun held(): Kept<FareTables>? = fetched ?: files.kept(URL, ::readFareFile)

    /** Whether the site gave an answer, if only a file this build does not take. */
    private suspend fun askSite(held: Kept<FareTables>?): Boolean {
        val answer =
            try {
                files.ask(URL, held, ::readFareFile)
            } catch (_: RefusedFileException) {
                return true
            }
        if (answer is Answer.Fresh) {
            fetched =
                Kept(answer.value, answer.toKeep.let { if (it == null) held?.etag else it.etag })
            files.keep(URL, answer)
        }
        return answer is Answer.Fresh
    }

    /** How long until the site may be asked again, as [PublishedMapSource.mapRefusedFor] has it. */
    public fun refusedFor(): Duration? = files.refusedFor(URL)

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
