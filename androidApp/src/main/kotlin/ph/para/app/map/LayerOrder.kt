package ph.para.app.map

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.Layer
import org.maplibre.android.style.layers.SymbolLayer

/** How the ids of the app's own layers start. The rest are the basemap's. */
private const val OWN = "para-"

private const val OPAQUE_MASK = 0xFFFFFF

/** Over the streets and buildings, and under every name, so that no line or box covers one. */
internal fun Style.addUnderNames(layer: Layer) {
    val firstName = layers.firstOrNull { it is SymbolLayer && !it.id.startsWith(OWN) }
    if (firstName == null) addLayer(layer) else addLayerBelow(layer, firstName.id)
}

/** An opaque colour as the map reads it out of a feature. */
internal fun Color.toCss(): String = "#%06X".format(toArgb() and OPAQUE_MASK)
