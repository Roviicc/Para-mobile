package ph.para.shared.domain

import ph.para.shared.model.RailLine
import ph.para.shared.model.TransportMode
import kotlin.math.abs
import kotlin.math.max

/*
 * Today's fares, kept in the code. A new fare is added ahead of its date, and the cards switch on
 * that day by themselves. The sources are in Para's docs/research/ltfrb-jeepney-fares.md and
 * docs/research/rail-fares.md.
 */

/** A traditional jeepney's (LTFRB's PUJ fare guides). */
private val JEEPNEY =
    listOf(
        RoadFareRule(
            from = "2023-10-08",
            minimumCentavos = 1300,
            minimumKm = 4,
            centavosPerKm = 180,
        ),
        RoadFareRule(
            from = "2026-09-28",
            minimumCentavos = 1400,
            minimumKm = 4,
            centavosPerKm = 200,
        ),
    )

/** The EDSA Carousel's (LTFRB's fare matrix). */
private val CAROUSEL =
    listOf(
        RoadFareRule(
            from = "2026-09-28",
            minimumCentavos = 1800,
            minimumKm = 5,
            centavosPerKm = 298,
        ),
    )

private const val HALF_FOR_STUDENTS_SENIORS_PWDS_FROM = "2025-07-16"

/** On LRT-2 and MRT-3, "until further notice" (DOTr). */
private const val HALF_FOR_ALL_FROM = "2026-03-23"

/** LRMC's stored value matrix, Dr. Santos to Fernando Poe Jr. */
private val LRT1_CARD =
    matrix(
        """
        16 19 20 22 23 26 27 28 29 31 32 33 34 36 37 38 39 40 41 42 43 45 46 49 52
        19 16 18 20 21 23 24 26 27 28 29 31 32 33 35 36 36 37 38 40 41 42 44 47 50
        20 18 16 18 19 22 22 24 25 27 28 29 30 32 33 34 35 36 37 38 39 40 42 45 48
        22 20 18 16 17 20 20 22 23 25 26 27 28 30 31 32 33 34 35 36 37 38 40 43 46
        23 21 19 17 16 18 19 21 22 23 25 26 27 29 30 31 32 33 34 35 36 37 39 42 45
        26 23 22 20 18 16 17 19 20 21 22 24 25 27 28 29 30 30 31 33 34 35 37 40 43
        27 24 22 20 19 17 16 18 19 20 22 23 24 26 27 28 29 30 31 32 33 34 36 39 42
        28 26 24 22 21 19 18 16 17 19 20 21 22 24 25 26 27 28 29 30 31 33 34 38 40
        29 27 25 23 22 20 19 17 16 18 19 20 21 23 24 25 26 27 28 29 30 32 33 37 39
        31 28 27 25 23 21 20 19 18 16 17 19 20 22 23 24 25 25 26 28 29 30 32 35 38
        32 29 28 26 25 22 22 20 19 17 16 17 19 20 21 22 23 24 25 27 28 29 31 34 37
        33 31 29 27 26 24 23 21 20 19 17 16 17 19 20 21 22 23 24 25 26 28 29 33 35
        34 32 30 28 27 25 24 22 21 20 19 17 16 18 19 20 21 22 23 24 25 27 28 32 34
        36 33 32 30 29 27 26 24 23 22 20 19 18 16 17 18 19 20 21 23 23 25 27 30 33
        37 35 33 31 30 28 27 25 24 23 21 20 19 17 16 17 18 19 20 21 22 24 25 29 31
        38 36 34 32 31 29 28 26 25 24 22 21 20 18 17 16 17 18 19 20 21 23 24 28 30
        39 36 35 33 32 30 29 27 26 25 23 22 21 19 18 17 16 17 18 20 20 22 23 27 30
        40 37 36 34 33 30 30 28 27 25 24 23 22 20 19 18 17 16 17 19 20 21 23 26 29
        41 38 37 35 34 31 31 29 28 26 25 24 23 21 20 19 18 17 16 18 19 20 22 25 28
        42 40 38 36 35 33 32 30 29 28 27 25 24 23 21 20 20 19 18 16 17 19 20 24 26
        43 41 39 37 36 34 33 31 30 29 28 26 25 23 22 21 20 20 19 17 16 18 19 23 25
        45 42 40 38 37 35 34 33 32 30 29 28 27 25 24 23 22 21 20 19 18 16 18 21 24
        46 44 42 40 39 37 36 34 33 32 31 29 28 27 25 24 23 23 22 20 19 18 16 20 22
        49 47 45 43 42 40 39 38 37 35 34 33 32 30 29 28 27 26 25 24 23 21 20 16 19
        52 50 48 46 45 43 42 40 39 38 37 35 34 33 31 30 30 29 28 26 25 24 22 19 16
        """,
    )

/** LRTA's stored value matrix, Recto to Antipolo. */
private val LRT2_CARD =
    matrix(
        """
        13 15 16 18 19 21 22 23 25 26 28 31 33
        15 13 15 17 18 19 21 22 24 25 27 29 32
        16 15 13 15 16 18 19 20 22 23 26 28 30
        18 17 15 13 15 16 17 19 20 22 24 26 29
        19 18 16 15 13 14 16 17 19 20 22 24 27
        21 19 18 16 14 13 15 16 18 19 21 23 26
        22 21 19 17 16 15 13 15 16 18 20 22 25
        23 22 20 19 17 16 15 13 15 16 19 21 23
        25 24 22 20 19 18 16 15 13 14 17 19 22
        26 25 23 22 20 19 18 16 14 13 16 18 21
        28 27 26 24 22 21 20 19 17 16 13 15 18
        31 29 28 26 24 23 22 21 19 18 15 13 16
        33 32 30 29 27 26 25 23 22 21 18 16 13
        """,
    )

private fun matrix(text: String): List<List<Int>> =
    text.trim().lines().map { row -> row.trim().split(' ').map(String::toInt) }

private fun List<List<Int>>.eachFare(change: (Int) -> Int): List<List<Int>> =
    map { row -> row.map(change) }

/** A ticket is the card's fare rounded up to the next ₱5. */
private const val TICKET_STEP_PESOS = 5
private const val LRT1_LEAST_TICKET_PESOS = 20

private fun ticketPesos(card: Int): Int =
    (card + TICKET_STEP_PESOS - 1) / TICKET_STEP_PESOS * TICKET_STEP_PESOS

private val LRT1 =
    RailFareTable(
        from = "2025-04-02",
        cardPesos = LRT1_CARD,
        ticketPesos = LRT1_CARD.eachFare { max(LRT1_LEAST_TICKET_PESOS, ticketPesos(it)) },
        discountFrom = HALF_FOR_STUDENTS_SENIORS_PWDS_FROM,
        halfForAllFrom = null,
        halving = Halving.CardExactTicketUp,
    )

private val LRT2 =
    RailFareTable(
        from = "2023-08-02",
        cardPesos = LRT2_CARD,
        ticketPesos = LRT2_CARD.eachFare(::ticketPesos),
        discountFrom = HALF_FOR_STUDENTS_SENIORS_PWDS_FROM,
        halfForAllFrom = HALF_FOR_ALL_FROM,
        halving = Halving.CardExactTicketUp,
    )

/** MRT-3's fare for each number of stations travelled, from none to its whole length. */
private val MRT3_BY_STATIONS = listOf(13, 13, 13, 16, 16, 20, 20, 20, 24, 24, 24, 28, 28)

private val MRT3_FARES =
    MRT3_BY_STATIONS.indices.map { from ->
        MRT3_BY_STATIONS.indices.map { to -> MRT3_BY_STATIONS[abs(from - to)] }
    }

private val MRT3 =
    RailFareTable(
        from = null,
        cardPesos = MRT3_FARES,
        ticketPesos = MRT3_FARES,
        discountFrom = HALF_FOR_STUDENTS_SENIORS_PWDS_FROM,
        halfForAllFrom = HALF_FOR_ALL_FROM,
        halving = Halving.WholePesosDown,
    )

/** The fares this build knows. */
public object FaresInCode : FareTables {
    /** An e-jeepney's class depends on its aircon, which a route does not record, so none here. */
    override fun roadRules(mode: TransportMode): List<RoadFareRule> =
        when (mode) {
            TransportMode.Jeepney -> JEEPNEY

            TransportMode.Busway -> CAROUSEL

            TransportMode.EJeepney,
            TransportMode.UvExpress,
            TransportMode.Bus,
            TransportMode.P2p,
            TransportMode.Tricycle,
            TransportMode.Lrt,
            TransportMode.Mrt,
            TransportMode.Ferry,
            -> emptyList()
        }

    override fun railTables(line: RailLine): List<RailFareTable> =
        when (line) {
            RailLine.Lrt1 -> listOf(LRT1)
            RailLine.Lrt2 -> listOf(LRT2)
            RailLine.Mrt3 -> listOf(MRT3)
        }
}
