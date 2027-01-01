package ph.para.app.map

import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import ph.para.app.direction
import ph.para.shared.model.Line
import ph.para.shared.model.LngLat
import kotlin.test.Test
import kotlin.test.assertEquals

class RouteFeaturesTest {
    @Test
    fun aDirectionIsDrawnUnderItsIdAndOneWithNoLineIsLeftOut() {
        val line = Line(listOf(LngLat(lng = 121.0, lat = 14.6), LngLat(lng = 121.1, lat = 14.5)))
        val drawn = routeFeatures(listOf(direction("a", line), direction("b", null))).features()
        assertEquals(listOf("a"), drawn?.map { it.id() })
        assertEquals(
            LineString.fromLngLats(
                listOf(Point.fromLngLat(121.0, 14.6), Point.fromLngLat(121.1, 14.5)),
            ),
            drawn?.single()?.geometry(),
        )
    }
}
