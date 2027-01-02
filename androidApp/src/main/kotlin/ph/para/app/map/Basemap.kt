package ph.para.app.map

import android.graphics.Bitmap
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import ph.para.shared.data.KeptOfflineMap
import ph.para.shared.data.OfflineMapFiles

/** The landmarks' source and layer, as the website's own style names them. */
internal const val LANDMARKS = "map-landmarks"

/**
 * What is drawn under the routes, ready for the map.
 *
 * @property style the whole style, as JSON.
 * @property pictures the places' markers, by the names the style's layers ask for them by.
 */
class Basemap(
    val style: String,
    val pictures: Map<String, Bitmap>,
)

/** The basemap, as a screen shows it. */
sealed interface BasemapState {
    data object Loading : BasemapState

    /** Neither the server nor a kept copy gave it. It is asked for again on its own. */
    data object Missing : BasemapState

    data class Ready(
        val basemap: Basemap,
    ) : BasemapState
}

/**
 * The served style drawn as the website draws it: its own tiles, sprite and letters, which change
 * with each build of the tiles, under the website's layers.
 */
internal fun dressed(
    served: JsonObject,
    layers: JsonArray,
): JsonObject {
    val sources = served["sources"] as? JsonObject ?: JsonObject(emptyMap())
    val changed: Map<String, JsonElement> =
        mapOf("sources" to JsonObject(sources + (LANDMARKS to noPlaces)), "layers" to layers)
    return JsonObject(served + changed)
}

/** The version of the style's own language, which has had no other for years. */
private const val STYLE_SPEC = 8

/** The style's source of tiles, as the website's layers name it. */
internal const val TILES = "openmaptiles"

/** What the server's style holds, from the offline map's own files: its tiles, markers and letters. */
internal fun servedFrom(kept: KeptOfflineMap): JsonObject =
    buildJsonObject {
        put("version", STYLE_SPEC)
        putJsonObject("sources") {
            putJsonObject(TILES) {
                put("type", "vector")
                put("url", "pmtiles://file://${kept.folder}/${OfflineMapFiles.TILES}")
            }
        }
        put("sprite", "file://${kept.folder}/${OfflineMapFiles.SPRITE}")
        put("glyphs", "file://${kept.folder}/${OfflineMapFiles.GLYPHS}")
    }

/** Every stack of fonts that words on the map are set in, the app's own words with them. */
internal fun fontStacksOf(layers: JsonArray): Set<List<String>> =
    layers.mapNotNullTo(mutableSetOf(MAP_FONTS.asList())) { layer ->
        val look = (layer as? JsonObject)?.get("layout") as? JsonObject
        (look?.get("text-font") as? JsonArray)?.map { it.jsonPrimitive.content }
    }

private val noPlaces =
    buildJsonObject {
        put("type", "geojson")
        putJsonObject("data") {
            put("type", "FeatureCollection")
            putJsonArray("features") {}
        }
    }
