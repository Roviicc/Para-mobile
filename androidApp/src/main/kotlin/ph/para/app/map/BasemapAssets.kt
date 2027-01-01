package ph.para.app.map

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.DisplayMetrics
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonArray

private const val LAYERS = "map/layers.json"
private const val PICTURES = "map/pictures"

/** How the website draws its basemap, copied into the app by `design-tokens/map/export.mjs`. */
class BasemapAssets(
    private val assets: AssetManager,
) {
    fun layers(): JsonArray =
        Json
            .parseToJsonElement(
                assets.open(LAYERS).bufferedReader().use { it.readText() },
            ).jsonArray

    fun pictures(): Map<String, Bitmap> =
        assets.list(PICTURES).orEmpty().associate { file ->
            file.removeSuffix(".png") to picture("$PICTURES/$file")
        }

    private fun picture(path: String): Bitmap {
        val bitmap = assets.open(path).use(BitmapFactory::decodeStream)
        // Drawn at twice its size on the map, which reads it from here.
        return bitmap.apply { density = DisplayMetrics.DENSITY_XHIGH }
    }
}
