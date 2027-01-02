package ph.para.shared.domain

import ph.para.shared.model.LngLat
import ph.para.shared.model.TileAddress
import ph.para.shared.model.WalkWay
import ph.para.shared.model.WayFacts
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The website's own cases (street-walk-test.mjs) on small made-up streets, in metres round [ORIGIN]. */
class StreetWalkTest {
    private val xScale = M_PER_DEG * cos(toRadians(ORIGIN.lat))
    private val minor = WayFacts(wayClass = "minor")

    private fun at(
        x: Double,
        y: Double,
    ) = LngLat(ORIGIN.lng + x / xScale, ORIGIN.lat + y / M_PER_DEG)

    private fun way(
        vararg points: Pair<Double, Double>,
        facts: WayFacts = minor,
        tile: TileAddress? = null,
    ) = WalkWay(listOf(points.map { (x, y) -> at(x, y) }), facts, tile)

    private fun StreetWalk.passesNear(
        x: Double,
        y: Double,
    ) = line.zipWithNext().any { (a, b) -> pointToSegmentM(at(x, y), a, b) <= 2 }

    private fun assertAbout(
        metres: Int,
        walk: StreetWalk,
        within: Int = 6,
    ) {
        assertNull(walk.straightBecause)
        assertTrue(abs(walk.metres - metres) < within, "${walk.metres} m")
    }

    @Test
    fun aSideStreetThatEndsOnTheMiddleOfAMainStreetMeetsIt() {
        val streets = listOf(way(-200.0 to 0.0, 200.0 to 0.0), way(0.0 to -150.0, 0.0 to 0.4))
        val walk = streetWalk(at(2.0, -140.0), at(150.0, 3.0), streets)
        assertAbout(293, walk)
        assertTrue(walk.passesNear(0.0, 0.0))
    }

    @Test
    fun twoStreetsThatCrossWithNoSharedPointMeetAtTheCrossing() {
        val streets = listOf(way(-200.0 to 0.0, 200.0 to 0.0), way(0.0 to -200.0, 0.0 to 200.0))
        assertAbout(304, streetWalk(at(2.0, -150.0), at(150.0, 2.0), streets))
    }

    @Test
    fun aStreetUnderABridgeDoesNotMeetIt() {
        fun walkWith(middle: WayFacts) =
            streetWalk(
                at(10.0, 3.0),
                at(10.0, 197.0),
                listOf(
                    way(-200.0 to 0.0, 200.0 to 0.0),
                    way(-200.0 to 200.0, 200.0 to 200.0),
                    way(-150.0 to 0.0, -150.0 to 200.0),
                    way(0.0 to -200.0, 0.0 to 200.0, facts = middle),
                ),
            )
        val road = WayFacts(wayClass = "secondary")
        val over = walkWith(road.copy(brunnel = "bridge", layer = 1))
        assertNull(over.straightBecause)
        assertTrue(over.metres > 500, "round the block, not up the bridge: ${over.metres}")
        assertTrue(walkWith(road).metres < 230)
    }

    @Test
    fun aMotorwayAndATrunkRoadAreNeverWalked() {
        for (roadClass in listOf("motorway", "trunk")) {
            val road = way(-200.0 to 0.0, 200.0 to 0.0, facts = WayFacts(wayClass = roadClass))
            val walk = streetWalk(at(190.0, 2.0), at(-190.0, 2.0), listOf(road))
            assertEquals(StraightReason.NoStreets, walk.straightBecause, roadClass)
        }
    }

    /** Straight along the trunk road is shorter, and the walk goes by the streets behind it. */
    @Test
    fun aWalkGoesRoundATrunkRoad() {
        val trunk = way(-200.0 to 0.0, 200.0 to 0.0, facts = WayFacts(wayClass = "trunk"))
        val behind =
            way(-150.0 to 5.0, -150.0 to 60.0, 150.0 to 60.0, 150.0 to 5.0)
        val walk = streetWalk(at(-150.0, 3.0), at(150.0, 3.0), listOf(trunk, behind))
        assertAbout(412, walk)
        assertTrue(walk.passesNear(0.0, 60.0))
        assertFalse(walk.passesNear(0.0, 0.0))
    }

    @Test
    fun aStreetCutAtATilesEdgeJoinsItsOtherHalfAndIsNotDoubled() {
        val edge = (13701.0 / (1 shl 14)) * 360 - 180
        val edgeX = (edge - ORIGIN.lng) * xScale
        val west = TileAddress(14, 13700, 7520)
        val streets =
            listOf(
                way(edgeX - 100 to 0.0, edgeX + 6 to 0.0, tile = west),
                way(edgeX - 6 to 0.3, edgeX + 100 to 0.3, tile = west.copy(x = 13701)),
            )
        assertAbout(184, streetWalk(at(edgeX - 90, 2.0), at(edgeX + 90, 2.0), streets), within = 4)
    }

    @Test
    fun withNoStreetsItIsTheStraightLine() {
        val (start, end) = at(0.0, 0.0) to at(300.0, 0.0)
        val walk = streetWalk(start, end, emptyList())
        assertEquals(StraightReason.NoStreets, walk.straightBecause)
        assertEquals(listOf(start, end), walk.line)
        assertEquals(haversine(start, end).roundToInt(), walk.metres.roundToInt())
    }

    @Test
    fun farFromEveryStreetItIsTheStraightLine() {
        val walk =
            streetWalk(
                at(0.0, 0.0),
                at(300.0, 0.0),
                listOf(way(0.0 to 180.0, 300.0 to 180.0)),
            )
        assertEquals(StraightReason.FarFromStreets, walk.straightBecause)
    }

    @Test
    fun withNoStreetBetweenTheTwoItIsTheStraightLine() {
        val apart = listOf(way(-50.0 to 5.0, 100.0 to 5.0), way(200.0 to 5.0, 350.0 to 5.0))
        val walk = streetWalk(at(0.0, 0.0), at(300.0, 0.0), apart)
        assertEquals(StraightReason.NoPath, walk.straightBecause)
    }

    /** 1.6 km of street to go 60 m. */
    @Test
    fun aVeryLongWayRoundIsGivenUpForTheStraightLine() {
        val spiral =
            way(
                0.0 to 5.0,
                0.0 to 190.0,
                -190.0 to 190.0,
                -190.0 to -190.0,
                250.0 to -190.0,
                250.0 to -10.0,
                60.0 to -10.0,
            )
        val walk = streetWalk(at(0.0, 0.0), at(60.0, 0.0), listOf(spiral))
        assertEquals(StraightReason.Detour, walk.straightBecause)
    }

    @Test
    fun itsMiddleIsHalfWayAlongItAndNotHalfWayAcross() {
        val corner = listOf(at(0.0, 0.0), at(300.0, 0.0), at(300.0, 100.0))
        assertTrue(haversine(at(200.0, 0.0), middleOf(corner)) < 1)
        assertEquals(at(5.0, 5.0), middleOf(listOf(at(5.0, 5.0), at(5.0, 5.0))))
    }

    @Test
    fun noLogIsToldWhereAWalkStarts() {
        val walk = streetWalk(at(0.0, 0.0), at(300.0, 0.0), emptyList())
        assertFalse(walk.toString().contains("121"))
    }

    private companion object {
        val ORIGIN = LngLat(121.0, 14.6)
    }
}
