package ph.para.app.spike

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import ph.para.shared.data.PublishedMapAddresses

/** What the spike draws, as GeoJSON text ready for MapLibre. */
data class SpikeRoutes(
    /** Every direction's overview, each with its `mode`. */
    val overviews: String,
    /** The one lit direction's full line. */
    val litLine: String,
)

/**
 * Reads just enough of the published map to draw it.
 *
 * Throwaway: it keeps no copy and refuses the whole file for one bad row. The real reader is the
 * shared core's, built to the published map's contract.
 *
 * Returns null when no direction has a line.
 */
suspend fun fetchSpikeRoutes(): SpikeRoutes? =
    HttpClient(OkHttp) {
        // A refused request throws, so an error page is never read as a map.
        expectSuccess = true
        install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
    }.use { client ->
        val index = client.get(PublishedMapAddresses.INDEX_URL).body<SpikeIndex>()
        check(index.schema == PublishedMapAddresses.INDEX_SCHEMA) {
            "The index has shape ${index.schema}, not ${PublishedMapAddresses.INDEX_SCHEMA}"
        }

        val drawn = index.variants.filter { it.overview != null }
        val lit = drawn.maxByOrNull { it.metres ?: 0.0 } ?: return@use null
        val line = client.get(PublishedMapAddresses.lineUrl(lit.id)).body<SpikeLine>()

        withContext(Dispatchers.Default) {
            SpikeRoutes(
                overviews = featureCollection(drawn.map { feature(it.overview, it.route.mode) }),
                litLine = featureCollection(listOf(feature(line.shape, lit.route.mode))),
            )
        }
    }

private fun featureCollection(features: List<JsonObject>): String =
    buildJsonObject {
        put("type", "FeatureCollection")
        put("features", buildJsonArray { features.forEach(::add) })
    }.toString()

private fun feature(
    geometry: JsonObject?,
    mode: String,
): JsonObject =
    buildJsonObject {
        put("type", "Feature")
        put("properties", JsonObject(mapOf("mode" to JsonPrimitive(mode))))
        put("geometry", geometry ?: JsonNull)
    }

@Serializable
private data class SpikeIndex(
    val schema: Int,
    val variants: List<SpikeDirection>,
)

@Serializable
private data class SpikeDirection(
    val id: String,
    val overview: JsonObject? = null,
    val metres: Double? = null,
    val route: SpikeRoute,
)

@Serializable
private data class SpikeRoute(
    val mode: String,
)

@Serializable
private data class SpikeLine(
    val shape: JsonObject? = null,
)
