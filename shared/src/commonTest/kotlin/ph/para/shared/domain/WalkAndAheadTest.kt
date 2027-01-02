package ph.para.shared.domain

import ph.para.shared.model.Direction
import ph.para.shared.model.LngLat
import ph.para.shared.parity.ParityMap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WalkAndAheadTest {
    private val map = ParityMap.madeUp.published
    private val jeep = ParityMap.madeUp.direction("jeep-out")
    private val board = ParityMap.madeUp.hotspot("palengke")

    private fun wayOf(direction: Direction) =
        NearWay(direction, board, board, distanceM = 0.0, rideM = 0.0)

    @Test
    fun itIsTheWalkAndTheFirstOfTheWayAhead() {
        val start = board.point.copy(lat = board.point.lat + 0.001)
        val framed = walkAndAhead(start, wayOf(jeep), map.hotspots)
        assertEquals(start, framed.first())
        val boarding = boardingFrom(start, jeep, map.hotspots, listOf(board.id))
        assertEquals(boarding?.onTheKerb(jeep), framed[1])
        assertEquals(boarding?.at, framed[2])
        val aheadM = Track(boarding?.ahead.orEmpty()).lengthM
        assertTrue(aheadM > 700, "$aheadM m is too short a way to be cut")
        assertEquals(600.0, Track(framed.drop(2)).lengthM, absoluteTolerance = 1.0)
    }

    /** A direction with no line has only its place to walk to. */
    @Test
    fun withNoLineItIsTheWalkAlone() {
        val start = LngLat(121.0, 14.6)
        val framed = walkAndAhead(start, wayOf(jeep.copy(line = null)), map.hotspots)
        assertEquals(listOf(start, board.point), framed)
    }
}
