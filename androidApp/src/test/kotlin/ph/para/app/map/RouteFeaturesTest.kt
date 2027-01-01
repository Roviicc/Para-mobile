package ph.para.app.map

import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import ph.para.shared.model.Confidence
import ph.para.shared.model.Direction
import ph.para.shared.model.Line
import ph.para.shared.model.LngLat
import ph.para.shared.model.Route
import ph.para.shared.model.TransportMode
import kotlin.test.Test
import kotlin.test.assertEquals

class RouteFeaturesTest {
    private fun direction(
        id: String,
        line: Line?,
    ) = Direction(
        id = id,
        routeId = "route",
        name = null,
        originTerminal = null,
        destinationTerminal = null,
        line = line,
        reversed = false,
        confidence = Confidence.Drawn,
        route =
            Route(
                id = "route",
                signboard = null,
                longName = null,
                mode = TransportMode.Jeepney,
                fareNote = null,
                headHotspotId = null,
                tailHotspotId = null,
                via = null,
                name = "Cubao – Pasig",
            ),
    )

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
