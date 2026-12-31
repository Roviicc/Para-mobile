package ph.para.shared.domain

import ph.para.shared.model.RailLine
import ph.para.shared.model.TransportMode
import ph.para.shared.parity.ParityMap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class FaresTest {
    private val date = "2026-12-31"

    @Test
    fun theTablesCanComeFromSomewhereElse() {
        val published =
            object : FareTables by FaresInCode {
                override fun roadRules(mode: TransportMode) =
                    listOf(
                        RoadFareRule(
                            from = "2027-01-01",
                            minimumCentavos = 1500,
                            minimumKm = 4,
                            centavosPerKm = 200,
                        ),
                    )
            }
        val fares = Fares(published)
        assertNull(fares.byDistance(TransportMode.Jeepney, metres = 900.0, date = date))
        assertEquals(
            Fare(regular = "₱15", discounted = "₱12"),
            fares.byDistance(TransportMode.Jeepney, metres = 900.0, date = "2027-01-01"),
        )
    }

    @Test
    fun aRideIsPricedByItsStationsOnATrainAndByItsMetresOnARoad() {
        val fares = Fares()
        val jeep = ParityMap.madeUp.direction("jeep-out")
        assertEquals(
            Fare(regular = "₱16–18", discounted = "₱12–15"),
            fares.ofRide(jeep, metres = 5500.0, from = "Kanluran", to = "Silangan", date = date),
        )
        val train =
            jeep.copy(
                route = jeep.route.copy(mode = TransportMode.Lrt, routeCode = "LRT-1"),
            )
        assertEquals(
            fares.byStation(RailLine.Lrt1, from = "EDSA", to = "Carriedo", date = date),
            fares.ofRide(train, metres = 1.0, from = "EDSA", to = "Carriedo", date = date),
        )
        assertNull(fares.ofRide(train, metres = 1.0, from = "EDSA", to = null, date = date))
    }

    @Test
    fun everyRailTableHasAFareBetweenEveryTwoStations() {
        val stations = mapOf(RailLine.Lrt1 to 25, RailLine.Lrt2 to 13, RailLine.Mrt3 to 13)
        for ((line, count) in stations) {
            val table = FaresInCode.railTable(line)
            for (matrix in listOf(table.cardPesos, table.ticketPesos)) {
                assertEquals(List(count) { count }, matrix.map { it.size }, line.code)
            }
        }
    }
}
