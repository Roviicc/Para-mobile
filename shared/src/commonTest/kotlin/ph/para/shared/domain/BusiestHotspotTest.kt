package ph.para.shared.domain

import ph.para.shared.model.Confidence
import ph.para.shared.model.Direction
import ph.para.shared.model.Hotspot
import ph.para.shared.model.HotspotKind
import ph.para.shared.model.HotspotLink
import ph.para.shared.model.LngLat
import ph.para.shared.model.Route
import ph.para.shared.model.TransportMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class BusiestHotspotTest {
    private val hotspots = listOf("a", "b", "c").map(::hotspot)
    private val directions =
        listOf(direction("1", "x"), direction("1-back", "x"), direction("2", "y"))

    private fun busiest(vararg links: Pair<String, String>) =
        busiestHotspot(
            hotspots,
            links.map { HotspotLink(it.first, it.second, 0.0) },
            directions,
        )?.id

    @Test
    fun theMostRoutesWin() = assertEquals("b", busiest("1" to "a", "1" to "b", "2" to "b"))

    @Test
    fun aRoutesTwoDirectionsCountOnce() =
        assertEquals("b", busiest("1" to "a", "1-back" to "a", "1" to "b", "2" to "b"))

    @Test
    fun theFirstWinsATie() = assertEquals("a", busiest("1" to "c", "1" to "a", "2" to "b"))

    @Test
    fun aLinkToNoRouteCountsForNothing() = assertNull(busiest("gone" to "a"))

    private fun hotspot(id: String) =
        Hotspot(
            id = id,
            name = id,
            informal = null,
            aliases = emptyList(),
            kind = HotspotKind.Hintuan,
            point = LngLat(121.0, 14.6),
            area = null,
            note = null,
            createdAt = "",
        )

    private fun direction(
        id: String,
        routeId: String,
    ) = Direction(
        id = id,
        routeId = routeId,
        name = null,
        originTerminal = null,
        destinationTerminal = null,
        line = null,
        reversed = false,
        confidence = Confidence.Drawn,
        route =
            Route(
                id = routeId,
                signboard = null,
                longName = null,
                mode = TransportMode.Jeepney,
                fareNote = null,
                headHotspotId = null,
                tailHotspotId = null,
                via = null,
                name = "A – B",
            ),
    )
}
