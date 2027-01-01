package ph.para.app.map

import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.expressions.Expression.exponential
import org.maplibre.android.style.expressions.Expression.interpolate
import org.maplibre.android.style.expressions.Expression.stop
import org.maplibre.android.style.expressions.Expression.zoom
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point
import ph.para.app.design.ParaColors
import ph.para.shared.model.CommuterWhere
import ph.para.shared.model.LngLat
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

/** Metres to a dp at the equator with the whole world on one 512 dp tile. */
private const val METRES_PER_DP_AT_ZOOM_0 = 78_271.517
private const val CLOSEST_ZOOM = 22

/** Adds the circle round the commuter's dot, with none yet. The dot itself is drawn over the map. */
internal fun Style.addCommuterLayer() {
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
}

/**
 * How the circle looks, wherever it is.
 *
 * @param isSpent nothing is worked out from where they are, and the circle is as grey as the dot.
 */
internal fun Style.showCommuter(
    where: CommuterWhere?,
    isSpent: Boolean,
) {
    if (where != null) {
        val fill = ParaColors.mapLocatorIndicatorOverlaySurface
        val edge = ParaColors.mapLocatorIndicatorOverlayBorder
        getLayer(ACCURACY)?.setProperties(
            PropertyFactory.circleRadius(radiusOf(where)),
            PropertyFactory.circleColor(paint(if (isSpent) ParaColors.contentDisabled else fill)),
            PropertyFactory.circleStrokeColor(
                paint(if (isSpent) ParaColors.contentDisabled else edge),
            ),
        )
    }
}

/** @param at where the middle of the circle is now. Null for no circle. */
internal fun Style.showCommuterAt(at: LngLat?) {
    // Another style is on its way, and this one takes nothing any more.
    if (!isFullyLoaded) return
    val middle = at?.let { Feature.fromGeometry(Point.fromLngLat(it.lng, it.lat)) }
    getSourceAs<GeoJsonSource>(COMMUTER)
        ?.setGeoJson(FeatureCollection.fromFeatures(listOfNotNull(middle)))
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
