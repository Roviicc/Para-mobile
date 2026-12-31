package ph.para.app.spike

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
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

private val json = Json { ignoreUnknownKeys = true }

/**
 * Reads just enough of the published map to draw it.
 *
 * Throwaway: it keeps no copy and refuses the whole file for one bad row. The real reader is the
 * shared core's, built to the published map's contract.
 *
 * Returns null when no direction has a line. Throws [SerializationException] for an answer that is
 * not the map: a missing JSON file is answered with a page of HTML, and a 200.
 */
suspend fun fetchSpikeRoutes(): SpikeRoutes? =
    withContext(Dispatchers.Default) {
        // A refused request throws, so an error page is never read as a map.
        HttpClient(OkHttp) { expectSuccess = true }.use { client ->
            val index = client.read<SpikeIndex>(PublishedMapAddresses.INDEX_URL)
            if (index.schema != PublishedMapAddresses.INDEX_SCHEMA) {
                throw SerializationException("The index has shape ${index.schema}")
            }

            val drawn = index.variants.filter { it.overview != null }
            val lit = drawn.maxByOrNull { it.metres ?: 0.0 } ?: return@use null
            val line = client.read<SpikeLine>(PublishedMapAddresses.lineUrl(lit.id))

            SpikeRoutes(
                overviews = featureCollection(drawn.map { feature(it.overview, it.route.mode) }),
                litLine = featureCollection(listOf(feature(line.shape, lit.route.mode))),
            )
        }
    }

private suspend inline fun <reified T> HttpClient.read(url: String): T =
    json.decodeFromString(get(url).bodyAsText())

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
