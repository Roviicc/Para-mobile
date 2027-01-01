package ph.para.app.map

import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.expressions.Expression.exponential
import org.maplibre.android.style.expressions.Expression.interpolate
import org.maplibre.android.style.expressions.Expression.linear
import org.maplibre.android.style.expressions.Expression.stop
import org.maplibre.android.style.expressions.Expression.zoom
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point
import ph.para.app.design.ParaColors
import ph.para.shared.model.CommuterWhere
import kotlin.math.cos
import kotlin.math.pow

private const val COMMUTER = "para-commuter"
private const val ACCURACY = "para-commuter-accuracy"

/** The circle says how sure the phone is, held between these, in metres, as on the website. */
private const val LEAST_M = 40.0
private const val MOST_M = 80.0
private const val CIRCLE_OPACITY = 0.15f
private const val EDGE_OPACITY = 0.75f
private const val EDGE_DP = 0.6f

/** The dot is whole from street level in, and shrinks to this from there out. */
private const val WHOLE_FROM_ZOOM = 16f
private const val SMALLEST_TO_ZOOM = 12f
private const val SMALLEST = 0.54f

/** Metres to a dp at the equator with the whole world on one 512 dp tile. */
private const val METRES_PER_DP_AT_ZOOM_0 = 78_271.517
private const val CLOSEST_ZOOM = 22

/** Adds the commuter's dot over everything, with no dot yet. */
internal fun Style.addCommuterLayer() {
    addImage(COMMUTER, locatorDot())
    addSource(GeoJsonSource(COMMUTER))
    addLayer(
        CircleLayer(ACCURACY, COMMUTER).withProperties(
            PropertyFactory.circleColor(paint(ParaColors.mapLocatorIndicatorOverlaySurface)),
            PropertyFactory.circleOpacity(CIRCLE_OPACITY),
            PropertyFactory.circleStrokeColor(paint(ParaColors.mapLocatorIndicatorOverlayBorder)),
            PropertyFactory.circleStrokeOpacity(EDGE_OPACITY),
            PropertyFactory.circleStrokeWidth(EDGE_DP),
        ),
    )
    addLayer(
        SymbolLayer(COMMUTER, COMMUTER).withProperties(
            PropertyFactory.iconImage(COMMUTER),
            PropertyFactory.iconAllowOverlap(true),
            PropertyFactory.iconIgnorePlacement(true),
            PropertyFactory.iconSize(
                interpolate(
                    linear(),
                    zoom(),
                    stop(SMALLEST_TO_ZOOM, SMALLEST),
                    stop(WHOLE_FROM_ZOOM, 1f),
                ),
            ),
        ),
    )
}

internal fun Style.showCommuter(where: CommuterWhere?) {
    val dot = where?.let { Feature.fromGeometry(Point.fromLngLat(it.at.lng, it.at.lat)) }
    if (where != null) {
        getLayer(ACCURACY)?.setProperties(PropertyFactory.circleRadius(radiusOf(where)))
    }
    getSourceAs<GeoJsonSource>(COMMUTER)
        ?.setGeoJson(FeatureCollection.fromFeatures(listOfNotNull(dot)))
}

/** So many metres on the ground, which are twice as wide with each zoom. */
private fun radiusOf(where: CommuterWhere): Expression {
    val metres = where.accuracyM.coerceIn(LEAST_M, MOST_M)
    val farOut = metres / (METRES_PER_DP_AT_ZOOM_0 * cos(Math.toRadians(where.at.lat)))
    return interpolate(
        exponential(2f),
        zoom(),
        stop(0, farOut),
        stop(CLOSEST_ZOOM, farOut * 2.0.pow(CLOSEST_ZOOM)),
    )
}
