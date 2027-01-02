package ph.para.app.map

import com.google.gson.JsonObject
import org.maplibre.geojson.Feature
import org.maplibre.geojson.LineString
import org.maplibre.geojson.MultiLineString
import org.maplibre.geojson.Point
import org.maplibre.geojson.Polygon
import ph.para.shared.model.LngLat
import ph.para.shared.model.WayFacts
import kotlin.test.Test
import kotlin.test.assertEquals

/** A street as MapLibre hands it over, read for the walk. */
class WayOfTest {
    private val from = Point.fromLngLat(121.0, 14.6)
    private val to = Point.fromLngLat(121.001, 14.6)
    private val line = listOf(LngLat(121.0, 14.6), LngLat(121.001, 14.6))

    @Test
    fun eachKindOfShapeIsItsLines() {
        val points = listOf(from, to)
        val shapes =
            listOf(
                LineString.fromLngLats(points) to listOf(line),
                MultiLineString.fromLngLats(listOf(points, points)) to listOf(line, line),
                Polygon.fromLngLats(listOf(points)) to listOf(line),
                from to emptyList(),
            )
        for ((shape, lines) in shapes) {
            assertEquals(lines, wayOf(Feature.fromGeometry(shape)).lines, shape.type())
        }
    }

    @Test
    fun whatTheTilesSayOfItIsRead() {
        val said = JsonObject()
        said.addProperty("class", "path")
        said.addProperty("subclass", "footway")
        said.addProperty("brunnel", "bridge")
        said.addProperty("layer", 1)
        said.addProperty("access", "no")
        said.addProperty("foot", "yes")
        said.addProperty("ramp", 1)
        said.addProperty("indoor", 0)
        assertEquals(
            WayFacts("path", "footway", "bridge", 1, "no", "yes", isRamp = true, isIndoor = false),
            wayOf(Feature.fromGeometry(from, said)).facts,
        )
    }

    @Test
    fun whatTheyDoNotSayIsLeftOut() {
        assertEquals(WayFacts(), wayOf(Feature.fromGeometry(from)).facts)
    }
}
