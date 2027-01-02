package ph.para.shared.domain

import ph.para.shared.model.Direction
import ph.para.shared.model.LngLat
import ph.para.shared.parity.ParityMap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The made-up map's jeep and P2P go east along 14.6° N, and back west. */
class WalkToBoardTest {
    private val map = ParityMap.madeUp.published
    private val board = ParityMap.madeUp.hotspot("palengke")
    private val start = LngLat(121.041, 14.601)

    private fun direction(id: String) = ParityMap.madeUp.direction(id)

    private fun opened(direction: Direction) =
        NearWay(direction, board, board, distanceM = 0.0, rideM = 0.0)

    private fun metresOffTheLine(
        end: LngLat,
        direction: Direction,
    ) = direction.points.zipWithNext().minOf { (a, b) -> pointToSegmentM(end, a, b) }

    @Test
    fun aJeepIsWalkedToAtItsKerbOnTheRoadNearestTheStart() {
        val jeep = direction("jeep-out")
        val walk = assertNotNull(walkToBoard(start, jeep, opened(jeep), map))
        assertEquals(start, walk.start)
        assertEquals(KERB_M, metresOffTheLine(walk.end, jeep), absoluteTolerance = 0.1)
        assertEquals(start.lng, walk.end.lng, absoluteTolerance = 1e-4)
        assertNull(walk.place)
    }

    /** It goes the other way, so its kerb is the other one. */
    @Test
    fun viceVersaIsWalkedToAcrossTheRoad() {
        val opened = opened(direction("jeep-out"))
        val there = assertNotNull(walkToBoard(start, opened.direction, opened, map))
        val back = assertNotNull(walkToBoard(start, direction("jeep-back"), opened, map))
        assertTrue(there.end.lat < back.end.lat, "eastbound is boarded on the south side")
        assertEquals(2 * KERB_M, haversine(there.end, back.end), absoluteTolerance = 0.5)
    }

    @Test
    fun aP2pIsWalkedToAtTheKerbByItsPlaceWhichIsNamed() {
        val p2p = direction("p2p-out")
        val atStart = opened(p2p).copy(board = ParityMap.madeUp.hotspot("kanluran"))
        val walk = assertNotNull(walkToBoard(start, p2p, atStart, map))
        assertEquals("Kanluran", walk.place)
        assertEquals(KERB_M, metresOffTheLine(walk.end, p2p), absoluteTolerance = 0.1)
    }

    /** Its station is in the middle of the road. */
    @Test
    fun theCarouselIsWalkedToOnItsLine() {
        val carousel = direction("carousel-out")
        val atStation = opened(carousel).copy(board = ParityMap.madeUp.hotspot("ortigas"))
        val walk = assertNotNull(walkToBoard(LngLat(121.061, 14.61), carousel, atStation, map))
        assertEquals("Ortigas", walk.place)
        assertEquals(0.0, metresOffTheLine(walk.end, carousel), absoluteTolerance = 0.01)
    }

    @Test
    fun withNoLineTheWayOpenedIsWalkedToAtItsPlaceAndTheOtherWayNowhere() {
        val slot = direction("jeep-out").copy(line = null)
        val walk = assertNotNull(walkToBoard(start, slot, opened(slot), map))
        assertEquals(board.point, walk.end)
        assertEquals("Palengke", walk.place)
        val other = direction("jeep-back").copy(line = null)
        assertNull(walkToBoard(start, other, opened(slot), map))
    }

    @Test
    fun noLogIsToldWhereItStarts() {
        val jeep = direction("jeep-out")
        assertFalse(walkToBoard(start, jeep, opened(jeep), map).toString().contains("121"))
    }
}
