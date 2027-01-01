package ph.para.app.map

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.util.DisplayMetrics
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.createBitmap
import com.google.gson.JsonObject
import org.maplibre.android.maps.ImageContent
import org.maplibre.android.maps.ImageStretches
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression.eq
import org.maplibre.android.style.expressions.Expression.get
import org.maplibre.android.style.expressions.Expression.neq
import org.maplibre.android.style.expressions.Expression.toColor
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point
import ph.para.app.design.ParaColors
import ph.para.shared.model.LngLat

/**
 * A place on an open trip, as the map marks it.
 *
 * @property words what its label says: its name, and for an end which end it is.
 * @property isAnEnd where the trip starts or ends, in that end's colour and not the line's.
 */
internal data class TripMark(
    val at: LngLat,
    val words: String,
    val color: Color,
    val ink: Color,
    val isAnEnd: Boolean,
)

private const val MARKS = "para-trip-marks"
private const val STOP_NAMES = "para-trip-names"
private const val END_NAMES = "para-trip-ends"

private const val COLOR = "color"
private const val INK = "ink"
private const val WORDS = "words"
private const val PILL = "pill"
private const val END = "end"

private const val DOT_DP = 6f
private const val WORDS_SP = 14f

/** So far from its dot a label stands, in ems: a stop's at its right, an end's over it. */
private val beside = arrayOf(1.6f, 0f)
private val over = arrayOf(0f, -1.7f)

/** Farther out than this, 3 km to the website's scale bar, the stops are dots with no names. */
private const val NAMES_FROM_ZOOM = 11.302f

internal fun Style.addTripMarkLayers() {
    addSource(GeoJsonSource(MARKS))
    addLayer(
        CircleLayer(MARKS, MARKS).withProperties(
            PropertyFactory.circleRadius(DOT_DP),
            PropertyFactory.circleColor(paint(ParaColors.textOnFill)),
            PropertyFactory.circleStrokeWidth(DOT_DP),
            PropertyFactory.circleStrokeColor(toColor(get(COLOR))),
        ),
    )
    addLayer(
        names(STOP_NAMES, Property.TEXT_ANCHOR_LEFT, beside)
            .withFilter(neq(get(END), true))
            .apply { minZoom = NAMES_FROM_ZOOM },
    )
    // Last, so that an end keeps its name where a stop's is in its way.
    addLayer(names(END_NAMES, Property.TEXT_ANCHOR_BOTTOM, over).withFilter(eq(get(END), true)))
}

private fun names(
    id: String,
    anchor: String,
    offset: Array<Float>,
) = SymbolLayer(id, MARKS).withProperties(
    PropertyFactory.textField(get(WORDS)),
    PropertyFactory.textFont(MAP_FONTS),
    PropertyFactory.textSize(WORDS_SP),
    PropertyFactory.textColor(toColor(get(INK))),
    PropertyFactory.textAnchor(anchor),
    PropertyFactory.textOffset(offset),
    PropertyFactory.iconImage(get(PILL)),
    PropertyFactory.iconTextFit(Property.ICON_TEXT_FIT_BOTH),
)

internal fun Style.showTripMarks(marks: List<TripMark>) {
    marks.map { it.color }.distinct().forEach(::addPill)
    val features =
        marks.map { mark ->
            val facts = JsonObject()
            facts.addProperty(WORDS, mark.words)
            facts.addProperty(COLOR, mark.color.toCss())
            facts.addProperty(INK, mark.ink.toCss())
            facts.addProperty(PILL, pillFor(mark.color))
            facts.addProperty(END, mark.isAnEnd)
            Feature.fromGeometry(Point.fromLngLat(mark.at.lng, mark.at.lat), facts)
        }
    getSourceAs<GeoJsonSource>(MARKS)?.setGeoJson(FeatureCollection.fromFeatures(features))
}

private fun pillFor(color: Color) = "para-pill-${color.toCss()}"

private const val PILL_SCALE = 3
private const val PILL_TALL_DP = 28f
private const val PILL_WIDE_DP = 32f

/** Inside the pill's own edges: 8 at the sides and 4 above and below, as on the website. */
private const val SIDE_DP = 8f
private const val ABOVE_DP = 4f

/** A round-ended label in a colour, which the map widens to hold a name. */
private fun Style.addPill(color: Color) {
    if (getImage(pillFor(color)) != null) return
    val wide = PILL_WIDE_DP * PILL_SCALE
    val tall = PILL_TALL_DP * PILL_SCALE
    val bitmap: Bitmap = createBitmap(wide.toInt(), tall.toInt())
    bitmap.density = DisplayMetrics.DENSITY_DEFAULT * PILL_SCALE
    val fill = Paint(Paint.ANTI_ALIAS_FLAG).also { it.color = color.toArgb() }
    Canvas(bitmap).drawRoundRect(0f, 0f, wide, tall, tall / 2, tall / 2, fill)
    val side = SIDE_DP * PILL_SCALE
    val above = ABOVE_DP * PILL_SCALE
    addImage(
        pillFor(color),
        bitmap,
        listOf(ImageStretches(tall / 2, wide - tall / 2)),
        listOf(ImageStretches(tall / 2 - 1, tall / 2 + 1)),
        ImageContent(side, above, wide - side, tall - above),
    )
}
