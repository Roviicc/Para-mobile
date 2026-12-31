package ph.para.shared.domain

import ph.para.shared.model.BesideStop
import ph.para.shared.model.Bound
import ph.para.shared.model.Direction
import ph.para.shared.model.Hotspot
import ph.para.shared.model.HotspotKind
import ph.para.shared.model.HotspotLink
import ph.para.shared.model.Line
import ph.para.shared.model.LinePass
import ph.para.shared.model.LngLat
import ph.para.shared.parity.ParityMap
import kotlin.math.cos
import kotlin.math.tan
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val LAT = 14.6
private const val LNG = 121.0

/** Half the side of the boxes here. */
private const val HALF_BOX_M = 30.0

/** A point so many metres east and north of one place in Metro Manila. */
private fun at(
    eastM: Number,
    northM: Number,
): LngLat =
    LngLat(
        lng = LNG + eastM.toDouble() / (M_PER_DEG * cos(toRadians(LAT))),
        lat = LAT + northM.toDouble() / M_PER_DEG,
    )

/** Lines and boxes the parity maps have none of. The website's answers, by its code. */
class RiddenLineTest {
    private val madeUp = ParityMap.madeUp
    private val jeep = madeUp.direction("jeep-out")

    private fun jeepAlong(vararg points: LngLat): Direction =
        jeep.copy(line = Line(points.asList()), metres = null)

    private fun loopAlong(vararg points: LngLat): Direction =
        jeepAlong(*points).let {
            val route = it.route.copy(isLoop = true, headHotspotId = null, tailHotspotId = null)
            it.copy(route = route)
        }

    private fun box(
        id: String,
        eastM: Number,
        northM: Number,
        kind: HotspotKind = HotspotKind.Hintuan,
    ): Hotspot {
        val (east, north) = eastM.toDouble() to northM.toDouble()
        val corners =
            listOf(-1 to -1, 1 to -1, 1 to 1, -1 to 1, -1 to -1).map { (x, y) ->
                at(east + x * HALF_BOX_M, north + y * HALF_BOX_M)
            }
        return madeUp.hotspot("palengke").copy(
            id = id,
            name = id,
            kind = kind,
            point = at(east, north),
            area = listOf(corners),
        )
    }

    private fun tripOn(
        direction: Direction,
        hotspots: List<Hotspot>,
        linked: List<Hotspot>,
        tipId: String? = null,
    ): Trip {
        val links = linked.mapIndexed { i, box -> HotspotLink(direction.id, box.id, i.toDouble()) }
        return Trip(direction, madeUp.published.copy(hotspots = hotspots, links = links), tipId)
    }

    private fun besideStop(
        id: String,
        fromM: Double,
        toM: Double,
    ) = LinePass(
        stretches = listOf(listOf(at(0, 0), at(1, 0))),
        key = "",
        beside = listOf(BesideStop(id, fromM, toM)),
    )

    private fun northboundPast(
        middleM: Double,
        lengthM: Double,
        isLoop: Boolean,
        vararg points: LngLat,
    ): WayPast =
        wayPast(
            Track(points.asList()),
            Span(middleM - lengthM / 2, middleM + lengthM / 2),
            Bound.Northbound,
            isLoop,
        )

    @Test
    fun aLineThatTurnsTheBoxsWayAnywhereInItGoesItsWay() {
        val turning = arrayOf(at(0, 0), at(300, 0), at(300, 60), at(340, 60))
        val way = northboundPast(middleM = 200.0, lengthM = 390.0, isLoop = false, *turning)
        assertEquals(WayPast.ItsWay, way)
    }

    @Test
    fun theRoadIsReadOverFortyMetresAtTheBox() {
        // A 12 m jog north: 23 degrees over 40 m, and only 14 over 60.
        val jog = arrayOf(at(0, 0), at(500, 0), at(500, 12), at(1000, 12))
        assertEquals(
            WayPast.ItsWay,
            northboundPast(middleM = 506.0, lengthM = 4.0, isLoop = false, *jog),
        )
    }

    @Test
    fun aRoadNearlySquareAcrossTheBoundGoesNeitherWayForSure() {
        for ((degrees, way) in mapOf(10.0 to WayPast.Unclear, 20.0 to WayPast.ItsWay)) {
            val slope = arrayOf(at(0, 0), at(1000, 1000 * tan(toRadians(degrees))))
            assertEquals(way, northboundPast(500.0, 4.0, isLoop = false, *slope), "$degrees")
        }
    }

    @Test
    fun aRoadSquareAcrossGoesTheWayOfTheWholeLineButOnALoop() {
        val across = arrayOf(at(0, 0), at(0, 500), at(200, 500), at(200, 1000))
        assertEquals(WayPast.ItsWay, northboundPast(600.0, 4.0, isLoop = false, *across))
        assertEquals(WayPast.Unclear, northboundPast(600.0, 4.0, isLoop = true, *across))
    }

    @Test
    fun aLineThatTurnsBackInTheBoxIsUnclear() {
        val spur = arrayOf(at(0, -500), at(0, 0), at(1, -500))
        assertEquals(WayPast.Unclear, northboundPast(500.0, 4.0, isLoop = false, *spur))
    }

    @Test
    fun aBoxWithABoundIsAStopWhereTheLineMayGoItsWay() {
        // South through the box, then round and west through it, which is neither way.
        val twice =
            jeepAlong(
                at(0, 300),
                at(0, -300),
                at(300, -300),
                at(300, 0),
                at(-600, 0),
                at(-600, 300),
            )
        val northbound =
            box("b", 0, 0).copy(bound = Bound.Northbound, directionIds = setOf(twice.id))
        val stop = RiddenLine(twice, listOf(northbound)).stops.single()
        assertEquals(1500.0, stop.metres, 1.0)
    }

    @Test
    fun aBoxTheDirectionIsLinkedToIsAStopWhateverItsLineReads() {
        val south = jeepAlong(at(0, 300), at(0, -300))
        val linked = box("b", 0, 0).copy(bound = Bound.Northbound, directionIds = setOf(south.id))
        assertEquals(300.0, RiddenLine(south, listOf(linked)).stops.single().metres, 1.0)
        val skipped = linked.copy(directionIds = emptySet())
        assertEquals(emptyList(), RiddenLine(south, listOf(skipped)).stops)
    }

    @Test
    fun aBoundIsForHintuansAndNeverForADirectionsOwnEnds() {
        val box = box("b", 0, 0).copy(bound = Bound.Northbound, directionIds = emptySet())
        val terminal = box.copy(kind = HotspotKind.Terminal)
        val loop = loopAlong(at(0, 0), at(1, 0))
        assertTrue(skipsBox(box, jeep))
        assertFalse(skipsBox(box.copy(id = "kanluran"), jeep))
        assertFalse(skipsBox(terminal, jeep))
        assertTrue(skipsBox(terminal, loop))
    }

    @Test
    fun aStopBesideALineDrawnFromItsFarEndIsMeasuredTheWayItIsRidden() {
        val back =
            madeUp
                .direction(
                    "jeep-back",
                ).copy(pass = besideStop("tabi-ng-daan", 100.0, 120.0))
        val ridden = RiddenLine(back, madeUp.published.hotspots)
        val metres = assertNotNull(ridden.metresTo("tabi-ng-daan"))
        assertEquals(ridden.track.lengthM - 110, metres, 0.01)
    }

    @Test
    fun theStartAndTheEndStayWhenTheyWouldChangePlaces() {
        // The line passes the box it goes to first, and the one it leaves from after it.
        val head = box("kanluran", 600, 0).copy(point = at(0, 0))
        val tail = box("silangan", 300, 0).copy(point = at(900, 0))
        val ridden = RiddenLine(jeepAlong(at(0, 0), at(900, 0)), listOf(head, tail))
        assertEquals(0.0, ridden.ends.fromM)
        assertEquals(ridden.track.lengthM, ridden.ends.toM)
    }

    @Test
    fun aRowTheLineStopsBesidePastItsEndIsListedAfterIt() {
        val ends = listOf(box("kanluran", 0, 0), box("silangan", 600, 0))
        val beside = box("beside", 900, 50)
        val direction =
            jeepAlong(at(0, 0), at(1200, 0)).copy(pass = besideStop("beside", 880.0, 920.0))
        val timeline = tripOn(direction, ends + beside, linked = listOf(beside)).timeline
        assertEquals(listOf("beside"), timeline.after.map { it.id })
        assertEquals(emptyList(), timeline.between)
    }

    private val square = arrayOf(at(0, 0), at(600, 0), at(600, 600), at(0, 600), at(0, 0))

    @Test
    fun aLoopsTipMayBeNamedByAnotherBoxOfItsPlace() {
        val first = box("first", 100, 0)
        val near = box("near", 300, 0).copy(informal = "Place")
        val far = box("far", 400, 0).copy(informal = "Place")
        val last = box("last", 600, 300)
        val boxes = listOf(first, near, far, last)
        val timeline = tripOn(loopAlong(*square), boxes, boxes, tipId = "far").timeline
        assertEquals("near", timeline.from?.id)
        assertEquals(listOf("last", "first"), timeline.between.map { it.id })
    }

    @Test
    fun aLoopWithNoTipLeavesFromAStopBesideItsLineToo() {
        val beside = box("beside", 100, 50)
        val passed = box("passed", 400, 0)
        val loop = loopAlong(*square).copy(pass = besideStop("beside", 90.0, 110.0))
        val trip = tripOn(loop, listOf(beside, passed), listOf(beside, passed))
        val ride = assertNotNull(trip.ride(startId = null, RideEnd.Row("passed")))
        assertEquals(300.0, ride.metres, 1.0)
    }

    @Test
    fun aLineOfNoPointsPutsARowsDotAtItsBox() {
        for (points in listOf(emptyArray(), arrayOf(at(0, 0)))) {
            val palengke = madeUp.hotspot("palengke")
            val direction = jeepAlong(*points).copy(pass = besideStop("palengke", 100.0, 120.0))
            val trip = tripOn(direction, madeUp.published.hotspots, listOf(palengke))
            assertEquals(palengke.point, trip.rowStops.single().at)
            assertNull(trip.ride("palengke", RideEnd.To))
        }
    }
}
