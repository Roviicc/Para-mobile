package ph.para.shared.domain

import ph.para.shared.model.RailLine
import ph.para.shared.model.TransportMode
import ph.para.shared.parity.ParityMap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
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
            val tables = FaresInCode.railTables(line)
            for (matrix in tables.flatMap { listOf(it.cardPesos, it.ticketPesos) }) {
                assertEquals(List(count) { count }, matrix.map { it.size }, line.code)
            }
        }
    }

    @Test
    fun aTrainsNewFareWaitsForItsDay() {
        val today = FaresInCode.railTables(RailLine.Mrt3).single()
        val fares =
            Fares(
                object : FareTables by FaresInCode {
                    override fun railTables(line: RailLine) =
                        listOf(today, today.copy(from = "2027-02-01", halfForAllFrom = null))
                },
            )
        val wholeLine = { date: String ->
            fares.byStation(RailLine.Mrt3, from = "North Avenue", to = "Taft Avenue", date = date)
        }
        assertEquals(Fare(regular = "₱14", discounted = "₱14"), wholeLine("2027-01-31"))
        assertEquals(Fare(regular = "₱28", discounted = "₱14"), wholeLine("2027-02-01"))
    }

    @Test
    fun aStationIsFoundByItsOtherNames() {
        val otherNames =
            listOf(
                Triple(RailLine.Lrt1, "United Nations", "UN Avenue"),
                Triple(RailLine.Lrt1, "Central Terminal", "Central"),
                Triple(RailLine.Lrt1, "Doroteo Jose", "D. Jose"),
                Triple(RailLine.Lrt1, "Monumento", "Yamaha Monumento"),
                Triple(RailLine.Lrt1, "Fernando Poe Jr.", "Roosevelt"),
                Triple(RailLine.Lrt2, "Betty Go - Belmonte", "Betty Go-Belmonte"),
                Triple(RailLine.Lrt2, "Cubao", "Araneta Center-Cubao"),
                Triple(RailLine.Mrt3, "Kamuning", "GMA-Kamuning"),
                Triple(RailLine.Mrt3, "Cubao", "Araneta Center - Cubao"),
            )
        for ((line, name, other) in otherNames) {
            assertNotNull(stationIndex(line, name), name)
            assertEquals(stationIndex(line, name), stationIndex(line, other), other)
        }
    }

    @Test
    fun aFewCentavosKeepTheirZero() {
        assertEquals("₱18.05", peso(1805))
    }
}
