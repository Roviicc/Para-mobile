package ph.para.app.map

import android.graphics.Color
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point
import ph.para.shared.model.LngLat

private const val COMMUTER = "para-commuter"

private const val DOT_RADIUS_DP = 8f
private const val DOT_EDGE_DP = 3f

/** Adds the commuter's dot over everything, with no dot yet. Plain, as the look is the owner's. */
internal fun Style.addCommuterLayer() {
    addSource(GeoJsonSource(COMMUTER))
    addLayer(
        CircleLayer(COMMUTER, COMMUTER).withProperties(
            PropertyFactory.circleColor(Color.WHITE),
            PropertyFactory.circleRadius(DOT_RADIUS_DP),
            PropertyFactory.circleStrokeColor(Color.BLACK),
            PropertyFactory.circleStrokeWidth(DOT_EDGE_DP),
        ),
    )
}

internal fun Style.showCommuter(at: LngLat?) {
    val dot = listOfNotNull(at?.let { Feature.fromGeometry(Point.fromLngLat(it.lng, it.lat)) })
    getSourceAs<GeoJsonSource>(COMMUTER)?.setGeoJson(FeatureCollection.fromFeatures(dot))
}
