package ph.para.app.map

import android.graphics.Bitmap
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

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

private val noPlaces =
    buildJsonObject {
        put("type", "geojson")
        putJsonObject("data") {
            put("type", "FeatureCollection")
            putJsonArray("features") {}
        }
    }
