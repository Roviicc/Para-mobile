package ph.para.shared.domain

import ph.para.shared.model.HotspotKind
import ph.para.shared.model.LngLat
import ph.para.shared.parity.ParityMap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class BoardingTest {
    private val map = ParityMap.madeUp.published
    private val jeep = ParityMap.madeUp.direction("jeep-out")

    /** A second box of the place the jeep goes to, beside where a commuter stands. */
    private val anotherSilangan =
        ParityMap.madeUp.hotspot("silangan").copy(
            id = "silangan-2",
            kind = HotspotKind.Hintuan,
            point = LngLat(121.0499, 14.6),
        )
    private val hotspots = map.hotspots + anotherSilangan
    private val atTheEnd = LngLat(121.05, 14.6)

    /** Vice Versa on the website can: its places leave out only the very box the route ends at. */
    @Test
    fun nobodyBoardsAtAnotherBoxOfThePlaceTheRideGoesTo() {
        assertNull(boardingFrom(atTheEnd, jeep, hotspots, places = listOf("silangan-2")))
        val board = boardingFrom(atTheEnd, jeep, hotspots, listOf("silangan-2", "palengke"))
        assertEquals("palengke", board?.place?.id)
    }

    @Test
    fun aSlotIsNotBoarded() {
        val slot = ParityMap.madeUp.direction("carousel-back")
        assertNull(boardingFrom(atTheEnd, slot, hotspots, placesBoarding(slot, map)))
    }
}
