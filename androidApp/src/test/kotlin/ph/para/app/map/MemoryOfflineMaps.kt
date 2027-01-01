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

private const val STYLE =
    """{"layers":[],"sources":{},"sprite":"https://tiles.para.ph/s/ofm","glyphs":""}"""

/** A phone that holds an offline map or none, and a server that offers none. */
class MemoryOfflineMaps(
    dispatcher: CoroutineDispatcher,
    fontStacks: Set<List<String>> = emptySet(),
) {
    private var kept: KeptOfflineMap? = null

    /** As if every byte of a map that is asked for had come before. */
    var hasAllTiles = false

    private val store =
        object : OfflineMapStore {
            override suspend fun kept() = this@MemoryOfflineMaps.kept

            override suspend fun length(
                map: OfflineMap,
                path: String,
            ) = if (hasAllTiles) map.bytes else 0L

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

            override suspend fun readWhole(
                map: OfflineMap,
                path: String,
            ): ByteArray? = null

            override suspend fun start(map: OfflineMap) = Unit

            override suspend fun started(): OfflineMap? = null

            override suspend fun sha256(
                map: OfflineMap,
                path: String,
            ) = map.sha256

            override suspend fun freeBytes() = Long.MAX_VALUE

            override suspend fun finish(map: OfflineMap) = keep(map.file.removeSuffix(".pmtiles"))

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
                        val isForTheStyle = "styles" in it.url.toString()
                        when {
                            isForTheStyle -> respond(STYLE)
                            "/s/" in it.url.toString() -> respond("marker")
                            else -> offer?.let(::respond) ?: respond("", HttpStatusCode.NotFound)
                        }
                    }
                },
            ),
        )

    val source = OfflineMapSource(server, MemoryStore(), store, { fontStacks }, dispatcher)

    /** Before the source is first asked. */
    fun keep(name: String) {
        val builtAt = Instant.parse("2026-12-18T12:00:00Z")
        val map = OfflineMap("$name.pmtiles", bytes = 79_000_000, sha256 = name, builtAt)
        kept = KeptOfflineMap(map, folder = "/offline/$name", storedBytes = 83_000_000)
    }
}
