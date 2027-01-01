package ph.para.app.map

import android.graphics.Color
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import ph.para.shared.model.Direction

private const val ROUTES = "para-routes"

private const val ROUTE_WIDTH_DP = 2f

/** Adds the routes' layer to a style, with no route on it yet. */
internal fun Style.addRouteLayers() {
    addSource(GeoJsonSource(ROUTES))
    addUnderNames(
        LineLayer(ROUTES, ROUTES).withProperties(
            // Plain on purpose: the lines' look is the owner's, and comes with the screens.
            PropertyFactory.lineColor(Color.BLACK),
            PropertyFactory.lineWidth(ROUTE_WIDTH_DP),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
        ),
    )
}

internal fun Style.showRoutes(routes: FeatureCollection) {
    getSourceAs<GeoJsonSource>(ROUTES)?.setGeoJson(routes)
}

/** Every direction that has a line, each under its own id. */
internal fun routeFeatures(directions: List<Direction>): FeatureCollection =
    FeatureCollection.fromFeatures(directions.mapNotNull(::routeFeature))

private fun routeFeature(direction: Direction): Feature? {
    val points = direction.line?.points ?: return null
    val line = LineString.fromLngLats(points.map { Point.fromLngLat(it.lng, it.lat) })
    return Feature.fromGeometry(line, null, direction.id)
}

/** Over the streets and buildings, and under every name, so that no line covers one. */
private fun Style.addUnderNames(layer: LineLayer) {
    val firstName = layers.takeLastWhile { it is SymbolLayer }.firstOrNull()
    if (firstName == null) addLayer(layer) else addLayerBelow(layer, firstName.id)
}
