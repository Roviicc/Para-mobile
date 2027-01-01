package ph.para.app.map

import com.google.gson.JsonObject
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import ph.para.shared.domain.railLineOf
import ph.para.shared.model.Direction
import ph.para.shared.model.LngLat

/** The train line a route runs on, by its code. Empty for every other route. */
internal const val LINE = "line"

/** Every direction that has a line, each under its own id. */
internal fun routeFeatures(directions: List<Direction>): FeatureCollection =
    FeatureCollection.fromFeatures(directions.mapNotNull(::routeFeature))

private fun routeFeature(direction: Direction): Feature? {
    val line = direction.line ?: return null
    val facts = JsonObject()
    facts.addProperty(LINE, railLineOf(direction.route.routeCode)?.code.orEmpty())
    return Feature.fromGeometry(line.points.toLineString(), facts, direction.id)
}

internal fun List<LngLat>.toLineString(): LineString =
    LineString.fromLngLats(map { Point.fromLngLat(it.lng, it.lat) })
