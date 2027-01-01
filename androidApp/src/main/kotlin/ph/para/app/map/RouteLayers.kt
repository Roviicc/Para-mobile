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
import ph.para.shared.model.Line

private const val ROUTES = "para-routes"

private const val LIT_ROUTE = "para-lit-route"

private const val ROUTE_WIDTH_DP = 2f
private const val LIT_WIDTH_DP = 6f

/** Adds the routes' layers to a style, with no route on them yet. */
internal fun Style.addRouteLayers() {
    addSource(GeoJsonSource(ROUTES))
    addSource(GeoJsonSource(LIT_ROUTE))
    addUnderNames(lineLayer(ROUTES, ROUTE_WIDTH_DP))
    addUnderNames(lineLayer(LIT_ROUTE, LIT_WIDTH_DP))
}

internal fun Style.showRoutes(routes: FeatureCollection) {
    getSourceAs<GeoJsonSource>(ROUTES)?.setGeoJson(routes)
}

/** Lights one line over the rest, or none. */
internal fun Style.showLit(line: Line?) {
    val lit = listOfNotNull(line?.let { Feature.fromGeometry(it.toLineString()) })
    getSourceAs<GeoJsonSource>(LIT_ROUTE)?.setGeoJson(FeatureCollection.fromFeatures(lit))
}

/** Plain on purpose: the lines' look is the owner's, and comes with the screens. */
private fun lineLayer(
    id: String,
    widthDp: Float,
): LineLayer =
    LineLayer(id, id).withProperties(
        PropertyFactory.lineColor(Color.BLACK),
        PropertyFactory.lineWidth(widthDp),
        PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
    )

/** Every direction that has a line, each under its own id. */
internal fun routeFeatures(directions: List<Direction>): FeatureCollection =
    FeatureCollection.fromFeatures(directions.mapNotNull(::routeFeature))

private fun routeFeature(direction: Direction): Feature? {
    val line = direction.line ?: return null
    return Feature.fromGeometry(line.toLineString(), null, direction.id)
}

private fun Line.toLineString(): LineString =
    LineString.fromLngLats(points.map { Point.fromLngLat(it.lng, it.lat) })

/** Over the streets and buildings, and under every name, so that no line covers one. */
private fun Style.addUnderNames(layer: LineLayer) {
    val firstName = layers.takeLastWhile { it is SymbolLayer }.firstOrNull()
    if (firstName == null) addLayer(layer) else addLayerBelow(layer, firstName.id)
}
