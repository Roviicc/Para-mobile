package ph.para.shared.domain

import ph.para.shared.model.TransportMode
import ph.para.shared.parity.ParityFares
import ph.para.shared.parity.ParityMap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class FaresTest {
    private val fares = ParityFares.published

    private fun ride(
        line: String?,
        from: String? = null,
        to: String? = null,
    ) = PricedRide(
        mode = if (line == null) "jeepney" else "lrt",
        line = line,
        metres = 900.0,
        from = from,
        to = to,
        date = "2026-12-31",
    )

    private fun pesos(
        regular: String,
        discounted: String,
    ) = RideFare.Pesos(Fare(regular, discounted))

    @Test
    fun aRideIsPricedByItsStationsOnATrainAndByItsMetresOnARoad() {
        val date = "2026-12-31"
        val jeep = ParityMap.madeUp.direction("jeep-out")
        assertEquals(
            pesos(regular = "₱16–18", discounted = "₱12–15"),
            fares.ofRide(jeep, metres = 5500.0, from = "Kanluran", to = "Silangan", date = date),
        )
        val train =
            jeep.copy(
                route = jeep.route.copy(mode = TransportMode.Lrt, routeCode = "LRT-1"),
            )
        assertEquals(
            assertNotNull(fares.of(ride("LRT-1", from = "EDSA", to = "Carriedo"))),
            fares.ofRide(train, metres = 1.0, from = "EDSA", to = "Carriedo", date = date),
        )
        assertNull(fares.ofRide(train, metres = 1.0, from = "EDSA", to = null, date = date))
    }

    @Test
    fun aLinePricedByItsStationsIsNeverPricedByItsMetres() {
        val jeepOnALine = ride("LRT-1", from = "EDSA", to = "Nowhere").copy(mode = "jeepney")
        assertNull(fares.of(jeepOnALine))
        assertNotNull(fares.of(jeepOnALine.copy(line = "No such line")))
    }

    @Test
    fun aNewFareWaitsForItsDay() {
        val rule = DistanceFareRule("2027-01-01", 1500, 4, 200, 20, 25)
        val tables =
            object : FareTables by NoFareTables {
                override fun distanceRules(mode: String) =
                    listOf(rule, rule.copy(from = "2027-02-01", minimumCentavos = 1600))
            }
        val on = { date: String -> Fares(tables).of(ride(line = null).copy(date = date)) }
        assertNull(on("2026-12-31"))
        assertEquals(pesos(regular = "₱15", discounted = "₱12"), on("2027-01-31"))
        assertEquals(pesos(regular = "₱16", discounted = "₱12–13"), on("2027-02-01"))
    }

    @Test
    fun aStationIsFoundByItsOtherNames() {
        val otherNames =
            listOf(
                Triple("LRT-1", "United Nations", "UN Avenue"),
                Triple("LRT-1", "Fernando Poe Jr.", "Roosevelt"),
                Triple("LRT-2", "Betty Go - Belmonte", "betty go-belmonte"),
                Triple("MRT-3", "Kamuning", "GMA-Kamuning"),
            )
        val ends = mapOf("LRT-1" to "EDSA", "LRT-2" to "Recto", "MRT-3" to "Taft Avenue")
        for ((line, name, other) in otherNames) {
            val fare = assertNotNull(fares.of(ride(line, from = ends[line], to = name)), name)
            assertEquals(fare, fares.of(ride(line, from = ends[line], to = other)), other)
        }
    }

    @Test
    fun withNoTablesNothingHasAFare() {
        assertNull(Fares(NoFareTables).of(ride(line = null)))
        assertNull(Fares(NoFareTables).of(ride("LRT-1", from = "EDSA", to = "Carriedo")))
    }

    @Test
    fun aFewCentavosKeepTheirZero() {
        assertEquals("₱18.05", peso(1805))
    }
}
