package ph.para.app.map

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockEngineConfig
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CoroutineDispatcher
import ph.para.app.MemoryStore
import ph.para.shared.data.KeptOfflineMap
import ph.para.shared.data.OfflineMap
import ph.para.shared.data.OfflineMapSource
import ph.para.shared.data.OfflineMapStore
import kotlin.time.Instant

/** A phone that holds an offline map or none, and a server that offers none. */
class MemoryOfflineMaps(
    dispatcher: CoroutineDispatcher,
) {
    private var kept: KeptOfflineMap? = null

    private val store =
        object : OfflineMapStore {
            override suspend fun kept() = this@MemoryOfflineMaps.kept

            override suspend fun length(
                map: OfflineMap,
                path: String,
            ) = 0L

            override suspend fun write(
                map: OfflineMap,
                path: String,
                at: Long,
                bytes: ByteArray,
            ) = Unit

            override suspend fun writeWhole(
                map: OfflineMap,
                path: String,
                bytes: ByteArray,
            ) = Unit

            override suspend fun sha256(
                map: OfflineMap,
                path: String,
            ) = map.sha256

            override suspend fun freeBytes() = Long.MAX_VALUE

            override suspend fun finish(map: OfflineMap) = Unit

            override suspend fun removeReplaced() = Unit

            override suspend fun removeUnfinished(except: OfflineMap?) = Unit

            override suspend fun removeAll() {
                this@MemoryOfflineMaps.kept = null
            }
        }

    /** What the server answers to being asked what it offers. */
    var offer: String? = null

    private val server =
        HttpClient(
            MockEngine(
                MockEngineConfig().apply {
                    this.dispatcher = dispatcher
                    addHandler {
                        offer?.let { respond(it) } ?: respond("", HttpStatusCode.NotFound)
                    }
                },
            ),
        )

    val source = OfflineMapSource(server, MemoryStore(), store, { emptySet() }, dispatcher)

    /** Before the source is first asked. */
    fun keep(name: String) {
        val builtAt = Instant.parse("2026-12-18T12:00:00Z")
        val map = OfflineMap("$name.pmtiles", bytes = 79_000_000, sha256 = name, builtAt)
        kept = KeptOfflineMap(map, folder = "/offline/$name", storedBytes = 83_000_000)
    }
}
