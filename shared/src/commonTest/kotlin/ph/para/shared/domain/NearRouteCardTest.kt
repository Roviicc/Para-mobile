package ph.para.shared.domain

import ph.para.shared.model.Confidence
import ph.para.shared.model.Direction
import ph.para.shared.model.Hotspot
import ph.para.shared.model.HotspotKind
import ph.para.shared.model.LngLat
import ph.para.shared.model.Route
import ph.para.shared.model.TransportMode
import ph.para.shared.parity.ParityFares
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val TODAY = "2027-01-01"

class NearRouteCardTest {
    private val quiapo = hotspot("q", "Quiapo")
    private val carriedo = hotspot("c", "Carriedo")

    private fun card(vararg ways: NearWay) =
        nearRouteCard(NearRoute("r", ways.toList()), ParityFares.published, TODAY)

    @Test
    fun waysAtOneSpotSayTheDistanceOnce() {
        val card = card(way("Baclaran", quiapo, 12.0), way("Recto", quiapo, 12.0))
        assertEquals("10 m", card.distance)
        assertEquals("Quiapo", card.place)
        assertEquals(listOf("Baclaran", "Recto"), card.rows.map { it.to })
        assertTrue(card.rows.all { it.distance == null && it.boardAt == null })
    }

    @Test
    fun aWayBoardedElsewhereSaysWhereAndHowFar() {
        val (near, far) = card(way("Baclaran", quiapo, 12.0), way("Recto", carriedo, 92.0)).rows
        assertEquals("10 m", near.distance)
        assertNull(near.boardAt)
        assertEquals("90 m", far.distance)
        assertEquals("Carriedo", far.boardAt)
    }

    @Test
    fun aJeepIsPricedByItsRideAndTheFerryIsFree() {
        val jeep = card(way("Baclaran", quiapo, 12.0)).rows.single()
        val ride = PricedRide("jeepney", null, RIDE_M, from = null, to = null, TODAY)
        val byDistance = assertIs<RideFare.Pesos>(ParityFares.published.of(ride))
        assertEquals(CardFare.Pesos(byDistance.fare.regular), jeep.fare)
        val ferry = card(way("Guadalupe", quiapo, 12.0, TransportMode.Ferry))
        assertEquals(CardFare.Free, ferry.rows.single().fare)
    }

    @Test
    fun aKindWithNoFareSaysSoOnTheCard() {
        assertTrue(card(way("Buendia", quiapo, 12.0, TransportMode.UvExpress)).hasNoFare)
    }

    @Test
    fun aLoopIsNamedByItselfAndNotByAnEnd() {
        val loop = way("UP - Ikot", quiapo, 12.0, isLoop = true)
        val row = card(loop).rows.single()
        assertTrue(row.isLoop)
        assertEquals("UP - Ikot", row.to)
    }

    private fun way(
        to: String,
        board: Hotspot,
        distanceM: Double,
        mode: TransportMode = TransportMode.Jeepney,
        isLoop: Boolean = false,
    ) = NearWay(
        direction = direction(if (isLoop) to else "${board.name} → $to", mode, isLoop),
        board = board,
        place = board,
        distanceM = distanceM,
        rideM = RIDE_M,
    )

    private fun direction(
        name: String,
        mode: TransportMode,
        isLoop: Boolean,
    ) = Direction(
        id = name,
        routeId = "r",
        name = name,
        originTerminal = null,
        destinationTerminal = null,
        line = null,
        reversed = false,
        confidence = Confidence.Drawn,
        route =
            Route(
                id = "r",
                signboard = null,
                longName = null,
                mode = mode,
                fareNote = null,
                headHotspotId = null,
                tailHotspotId = null,
                via = null,
                name = name,
                isLoop = isLoop,
            ),
    )

    private fun hotspot(
        id: String,
        name: String,
    ) = Hotspot(
        id = id,
        name = name,
        informal = null,
        aliases = emptyList(),
        kind = HotspotKind.Hintuan,
        point = LngLat(121.0, 14.6),
        area = null,
        note = null,
        createdAt = "",
    )

    private companion object {
        const val RIDE_M = 7_400.0
    }
}
