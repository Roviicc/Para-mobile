package ph.para.shared.domain

import ph.para.shared.model.CommuterWhere
import ph.para.shared.model.Direction
import ph.para.shared.model.Hotspot
import ph.para.shared.model.HotspotLink
import ph.para.shared.model.Line
import ph.para.shared.model.LngLat
import ph.para.shared.model.PublishedMap
import ph.para.shared.parity.ParityMap
import kotlin.math.cos
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

/** How near, how sure and which first, where the parity maps don't ask. The website's answers. */
class NearbyRulesTest {
    private val madeUp = ParityMap.madeUp
    private val jeep = madeUp.direction("jeep-out")
    private val p2p = madeUp.direction("p2p-out")
    private val kanluran = madeUp.hotspot("kanluran")

    /** So many metres east and north of where the jeep leaves. */
    private fun at(
        eastM: Number,
        northM: Number,
    ): LngLat =
        LngLat(
            lng = 121.02 + eastM.toDouble() / (M_PER_DEG * cos(toRadians(14.6))),
            lat = 14.6 + northM.toDouble() / M_PER_DEG,
        )

    private fun box(
        id: String,
        point: LngLat,
        informal: String = id,
    ): Hotspot =
        madeUp.hotspot("palengke").copy(id = id, informal = informal, point = point, area = null)

    private fun mapOf(
        direction: Direction,
        hotspots: List<Hotspot>,
        linked: List<String> = emptyList(),
    ): PublishedMap =
        madeUp.published.copy(
            directions = listOf(direction),
            hotspots = hotspots,
            links = linked.mapIndexed { i, id -> HotspotLink(direction.id, id, i.toDouble()) },
        )

    private fun near(
        map: PublishedMap,
        point: LngLat,
    ): NearWay? =
        RoutesNear(
            map,
        ).at(point, isKept = { true }, way = compassWay(null)).singleOrNull()?.ways?.single()

    private val square = listOf(at(0, 0), at(600, 0), at(600, 600), at(0, 600), at(0, 0))
    private val loop =
        jeep.copy(
            line = Line(square),
            route = jeep.route.copy(isLoop = true, headHotspotId = null, tailHotspotId = null),
        )

    @Test
    fun nearIsWithinFourHundredMetres() {
        val map = mapOf(p2p, listOf(kanluran))
        assertEquals("kanluran", near(map, at(0, 395))?.board?.id)
        assertNull(near(map, at(0, 405)))
    }

    @Test
    fun aRideStartsAtAnEndWithinAKilometreOfItsLine() {
        assertEquals(
            "kanluran",
            near(mapOf(p2p, listOf(kanluran.copy(point = at(0, 950)))), at(0, 950))?.board?.id,
        )
        assertNull(near(mapOf(p2p, listOf(kanluran.copy(point = at(0, 1100)))), at(0, 1100)))
    }

    @Test
    fun ofTwoPlacesAsNearTheOneLinkedFirstIsBoarded() {
        val (a, b) = box("a", at(100, 0)) to box("b", at(100, 0))
        val other = p2p.copy(id = "other", routeId = "other")
        val map =
            mapOf(p2p, listOf(a, b)).copy(
                directions = listOf(other, p2p),
                links =
                    listOf(
                        HotspotLink("other", "b", 0.0),
                        HotspotLink(p2p.id, "a", 0.0),
                        HotspotLink(p2p.id, "b", 1.0),
                    ),
            )
        assertEquals(listOf("b", "a"), RoutesNear(map).boardingPlaces(p2p.id).map { it.id })
    }

    @Test
    fun aLoopIsFlaggedDownAnywhereHoweverShort() {
        val short = loop.copy(line = Line(listOf(at(0, 0), at(15, 0), at(0, 15), at(0, 0))))
        val board = boardingFrom(at(5, 0), short, listOf(kanluran), places = emptyList())
        assertNull(board?.place)
        assertEquals(emptyList(), board?.behind)
        assertFalse(board?.ahead.isNullOrEmpty())
    }

    @Test
    fun aRideMayStartInThePlaceItGoesTo() {
        val end = madeUp.hotspot("pitx").copy(informal = kanluran.informal)
        val board = boardingFrom(at(0, 0), p2p, listOf(kanluran, end), listOf("kanluran"))
        assertEquals("kanluran", board?.place?.id)
    }

    @Test
    fun nothingIsBehindARideFromTheLinesOwnStart() {
        val board = boardingFrom(at(-50, 0), jeep, madeUp.published.hotspots, places = emptyList())
        assertEquals(emptyList(), board?.behind)
        assertEquals(jeep.line?.points, board?.ahead)
    }

    @Test
    fun aLoopsTipIsNearestTheCommuterOnlyWhenThePhoneIsSureAndTheyAreNear() {
        val places = listOf(box("a", at(0, 0)), box("b", at(600, 0)))
        val map = mapOf(loop, places, linked = listOf("a", "b"))
        val tipFrom = { point: LngLat, accuracyM: Double ->
            loopTip(loop, map, CommuterWhere(point, accuracyM), openedFrom = null)
        }
        assertEquals("b", tipFrom(at(600, 0), 200.0))
        assertEquals("a", tipFrom(at(600, 0), 201.0))
        assertEquals("b", tipFrom(at(1590, 0), 20.0))
        assertEquals("a", tipFrom(at(1610, 0), 20.0))
    }

    @Test
    fun aPlaceALoopPassesTwiceIsItsLastRow() {
        val places =
            listOf(
                box("a", at(0, 0)),
                box("b1", at(100, 0), informal = "B"),
                box("c", at(200, 0)),
                box("b2", at(300, 0), informal = "B"),
                box("d", at(400, 0)),
            )
        val map = mapOf(loop, places, linked = places.map { it.id })
        assertEquals("b2", loopTip(loop, map, where = null, openedFrom = places[1]))
    }

    @Test
    fun kilometresAreRoundedAsTheWebsiteRoundsThem() {
        val words =
            mapOf(
                996.0 to "1.0 km",
                1050.0 to "1.1 km",
                1150.0 to "1.1 km",
                1250.0 to "1.3 km",
                1450.0 to "1.4 km",
                2050.0 to "2.0 km",
                12_340.0 to "12.3 km",
            )
        for ((metres, text) in words) assertEquals(text, distanceInWords(metres), "$metres")
    }

    @Test
    fun theCommutersPlaceIsNotInWhatALogWouldPrint() {
        assertEquals("CommuterWhere(accuracyM=20.0)", CommuterWhere(at(0, 0), 20.0).toString())
        val point = NearbyPoint(NearbyFrom.Commuter, at(0, 0))
        assertEquals("NearbyPoint(from=Commuter)", point.toString())
    }
}
