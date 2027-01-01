package ph.para.app.map

import ph.para.shared.domain.haversine
import ph.para.shared.model.LngLat
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val ZOOM = 15.0

/** A dp on the ground at that zoom, here. */
private const val METRES_PER_DP = 2.311

class ChevronTrackTest {
    private val start = LngLat(lng = 121.0, lat = 14.6)
    private val east = listOf(start, LngLat(121.02, 14.6), LngLat(121.04, 14.6))
    private val all = ChevronView(120.0, 14.0, 122.0, 15.0, ZOOM)

    private fun trackOf(line: List<LngLat>) = ChevronTrack(line, earlier = emptyList())

    @Test
    fun theyAreAsFarApartOnTheScreenAsTheWebsites() {
        val (first, second) = trackOf(east).chevronsIn(all, flowedMs = 0.0)
        assertEquals(112 * METRES_PER_DP, haversine(first.at, second.at), absoluteTolerance = 1.0)
        assertEquals(90.0, first.degrees, absoluteTolerance = 0.01)
    }

    @Test
    fun aSecondMovesThemTwentyEightDpOn() {
        val before = trackOf(east).chevronsIn(all, flowedMs = 0.0).first()
        val after = trackOf(east).chevronsIn(all, flowedMs = 1000.0).first()
        assertEquals(28 * METRES_PER_DP, haversine(before.at, after.at), absoluteTolerance = 0.5)
        assertTrue(after.at.lng > before.at.lng)
    }

    @Test
    fun standingStillTheFirstIsHalfwayIn() {
        val first = trackOf(east).chevronsIn(all, flowedMs = null).first()
        assertEquals(56 * METRES_PER_DP, haversine(start, first.at), absoluteTolerance = 0.5)
    }

    @Test
    fun onlyThoseInSightArePlaced() {
        val view = ChevronView(121.0, 14.59, 121.01, 14.61, ZOOM)
        val placed = trackOf(east).chevronsIn(view, flowedMs = 0.0)
        assertTrue(placed.isNotEmpty() && placed.all { it.at.lng <= 121.01 })
    }

    @Test
    fun twoLinesOnOneRoadTheSameWayShareTheirs() {
        val beside = east.map { LngLat(it.lng, it.lat + 0.00003) }
        val (first, same) = chevronTracks(listOf(east, beside))
        assertTrue(first!!.chevronsIn(all, 0.0).isNotEmpty()) // A line of three points has a track.
        assertEquals(0, same?.chevronsIn(all, 0.0)?.size)
        val (_, back) = chevronTracks(listOf(east, beside.reversed()))
        assertTrue(back?.chevronsIn(all, 0.0).orEmpty().isNotEmpty())
    }

    @Test
    fun aLineOfOnePointHasNone() = assertNull(chevronTracks(listOf(listOf(start))).single())

    @Test
    fun aWiderViewHoldsAMapThatIsMovedButNotOneThatComesCloser() {
        val view = ChevronView(121.0, 14.5, 121.1, 14.6, ZOOM)
        val wide = view.widened()
        assertTrue(wide.holds(view.copy(west = 121.05, east = 121.15)))
        assertEquals(false, wide.holds(view.copy(west = 121.15, east = 121.25)))
        assertEquals(false, wide.holds(view.copy(zoom = ZOOM + 0.1)))
    }
}
