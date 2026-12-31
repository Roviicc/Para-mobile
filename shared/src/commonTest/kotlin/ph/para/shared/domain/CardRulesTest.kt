package ph.para.shared.domain

import ph.para.shared.model.Bound
import ph.para.shared.model.Direction
import ph.para.shared.model.Hotspot
import ph.para.shared.model.Livery
import ph.para.shared.model.Route
import ph.para.shared.model.TransportMode
import ph.para.shared.model.Vehicle
import ph.para.shared.parity.ParityMap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Rules the maps of the parity cases have nothing to ask of. The website's answers, by its code. */
class CardRulesTest {
    private val jeep = ParityMap.madeUp.direction("jeep-out")
    private val gitna = ParityMap.madeUp.hotspot("gitna-east")

    private fun direction(
        id: String,
        name: String?,
        isDrawn: Boolean = true,
        change: (Route) -> Route = { it },
    ): Direction =
        jeep.copy(
            id = id,
            routeId = id,
            name = name,
            line = jeep.line.takeIf { isDrawn },
            route = change(jeep.route.copy(id = id)),
        )

    private fun byMode(
        mode: TransportMode,
        code: String? = null,
    ): Direction = direction(mode.name, "A → B") { it.copy(mode = mode, routeCode = code) }

    private fun cardsOf(vararg directions: Direction): List<RouteCard> =
        routeCards(directions.asList(), isBack = false, Listing.WayRound) { _, _ -> false }

    @Test
    fun aLoopIsAPlaceOfItsOwn() {
        val loop =
            direction("loop", "Tala") {
                it.copy(isLoop = true, headHotspotId = null, tailHotspotId = null)
            }
        val cards = cardsOf(direction("route", "Tala → Cubao"), loop)
        assertEquals(listOf("Tala", "Tala"), cards.map { it.from })
        assertEquals(listOf("Cubao", LOOP_WORD), cards.map { it.rows.single().to })
    }

    @Test
    fun aPlaceKeepsTheTurnOfItsSlot() {
        val cards =
            cardsOf(
                direction("slot", "Tala → Cubao", isDrawn = false),
                direction("other", "Baclaran → Quiapo"),
                direction("drawn", "Tala → Novaliches"),
            )
        assertEquals(listOf("Tala", "Baclaran"), cards.map { it.from })
        assertEquals(listOf("Novaliches"), cards.first().rows.map { it.to })
    }

    @Test
    fun aDirectionWithNoNameReadsItsRoutesTheWayItRidesIt() {
        val there = direction("there", name = null) { it.copy(name = "Tala – Cubao via Zabarte") }
        assertEquals(DirectionEnds(from = "Tala", to = "Cubao"), directionEnds(there))
        val back = there.copy(reversed = true)
        assertEquals(DirectionEnds(from = "Cubao", to = "Tala"), directionEnds(back))
    }

    @Test
    fun aBlankInformalNameIsNone() {
        assertEquals("Written", hotspotLabel(gitna.copy(name = "Written", informal = "  ")))
        assertEquals("Said", hotspotLabel(gitna.copy(name = "Written", informal = " Said ")))
    }

    @Test
    fun theCarouselsStationsGoByTheirOtherNamesToo() {
        val bounds =
            mapOf(
                "MCU → One Ayala" to Bound.Southbound,
                "City of Dreams → Roosevelt" to Bound.Northbound,
                "MCU → Monumento" to null,
                "MCU → Nowhere" to null,
            )
        for ((name, bound) in bounds) {
            val carousel = direction("c", name) { it.copy(mode = TransportMode.Busway) }
            assertEquals(bound, railBound(carousel), name)
        }
    }

    @Test
    fun aRideWithNoLookOfItsOwnBorrowsOne() {
        val tricycle = byMode(TransportMode.Tricycle)
        assertEquals(Livery.Jeep, liveryOf(tricycle))
        assertNull(vehicleOf(tricycle))
        assertFalse(passesModePicks(tricycle, setOf(ModePick.Jeep)))
        assertEquals(Livery.UvExpress, liveryOf(byMode(TransportMode.P2p)))
    }

    @Test
    fun aTrainOfNoNamedLineIsNoLines() {
        for (mode in listOf(TransportMode.Lrt, TransportMode.Mrt)) {
            assertNull(vehicleOf(byMode(mode)))
            assertNull(railwayOf(byMode(mode)))
        }
        assertEquals(Vehicle.Mrt3, vehicleOf(byMode(TransportMode.Mrt, code = "MRT-3")))
    }

    @Test
    fun aRoadRouteStopsAtATrainsStationAndALineOnlyAtItsOwn() {
        val stationOf = { line: String? -> gitna.copy(line = line) }
        val served = { mode: TransportMode, code: String?, hotspot: Hotspot ->
            servedBy(hotspot, byMode(mode, code).route)
        }
        assertTrue(served(TransportMode.Jeepney, null, stationOf(null)))
        assertTrue(served(TransportMode.Jeepney, null, stationOf("LRT-1")))
        assertFalse(served(TransportMode.Jeepney, null, stationOf("PRFS")))
        assertTrue(served(TransportMode.Busway, null, stationOf("EDSA-C")))
        assertFalse(served(TransportMode.Busway, null, stationOf(null)))
        assertTrue(served(TransportMode.Lrt, "LRT-1", stationOf("LRT-1")))
        assertFalse(served(TransportMode.Lrt, "LRT-1", stationOf("LRT-2")))
        assertFalse(served(TransportMode.Lrt, null, stationOf("LRT-1")))
        assertFalse(served(TransportMode.Lrt, null, stationOf(null)))
    }

    @Test
    fun aBoxTheMapNoLongerHasStillHasItsOwnRow() {
        val gone = gitna.copy(id = "gone", name = "Gone", informal = null)
        val card =
            hintuanCard(gone, ParityMap.madeUp.published, isWholePlace = false, isFlipped = false)
        assertEquals(listOf("gone"), card.boxes.map { it.box.id })
        assertEquals(emptyList(), card.cards)
    }
}
