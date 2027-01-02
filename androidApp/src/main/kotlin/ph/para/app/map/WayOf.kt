package ph.para.app.map

import com.google.gson.JsonObject
import org.maplibre.geojson.Feature
import org.maplibre.geojson.LineString
import org.maplibre.geojson.MultiLineString
import org.maplibre.geojson.MultiPolygon
import org.maplibre.geojson.Point
import org.maplibre.geojson.Polygon
import ph.para.shared.model.LngLat
import ph.para.shared.model.WalkWay
import ph.para.shared.model.WayFacts

/** A street as MapLibre gives it, in the core's words. */
internal fun wayOf(feature: Feature): WalkWay =
    WalkWay(lines = linesOf(feature), facts = factsOf(feature.properties() ?: JsonObject()))

private fun linesOf(feature: Feature): List<List<LngLat>> {
    val lines =
        when (val shape = feature.geometry()) {
            is LineString -> listOf(shape.coordinates())
            is MultiLineString -> shape.coordinates()
            is Polygon -> shape.coordinates()
            is MultiPolygon -> shape.coordinates().flatten()
            else -> emptyList()
        }
    return lines.map { line -> line.map(Point::toLngLat) }
}

private fun Point.toLngLat() = LngLat(lng = longitude(), lat = latitude())

private fun factsOf(said: JsonObject) =
    WayFacts(
        wayClass = said.word("class"),
        subclass = said.word("subclass"),
        brunnel = said.word("brunnel"),
        layer = said.number("layer"),
        access = said.word("access"),
        foot = said.word("foot"),
        isRamp = said.number("ramp") == 1,
        isIndoor = said.number("indoor") == 1,
    )

private fun JsonObject.word(name: String): String? =
    get(name)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }?.asString

private fun JsonObject.number(name: String): Int? =
    get(name)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }?.asInt
