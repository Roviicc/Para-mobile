package ph.para.shared.domain

import ph.para.shared.model.RailLine
import ph.para.shared.model.TransportMode

/**
 * The fares in force, by date.
 *
 * [Fares] asks nothing else, so the tables can come from the code, as today's do ([FaresInCode]),
 * or from a published file, with no change to the rules that read them.
 *
 * A date is a day in Manila, `YYYY-MM-DD` ([manilaDate]).
 */
public interface FareTables {
    /** The rules that price a mode by distance, the newest last. Empty when none does. */
    public fun roadRules(mode: TransportMode): List<RoadFareRule>

    /** A train line's fares between its stations, the newest last. Empty when none is known. */
    public fun railTables(line: RailLine): List<RailFareTable>
}

/**
 * LTFRB's "add-on method": a minimum for the first kilometres, then an amount for each after.
 *
 * @property from the first day it applies.
 */
public data class RoadFareRule(
    val from: String,
    val minimumCentavos: Int,
    val minimumKm: Int,
    val centavosPerKm: Int,
)

/**
 * A train line's full fares, from each station (a row) to each (a column), in whole pesos. The
 * stations are in the order of the line's own list (Stations.kt), and all of them have to be there.
 * A change of any part of this, such as the end of a half fare, is another table from its day.
 *
 * @property from the first day the fares apply, or null when they have always been these.
 * @property cardPesos a beep card's.
 * @property ticketPesos a single journey ticket's, which is the same or more.
 * @property discountFrom the first day students, seniors and PWDs pay half.
 * @property halfForAllFrom the first day everyone pays half, or null when they don't. The two
 * halves don't stack.
 */
public data class RailFareTable(
    val from: String?,
    val cardPesos: List<List<Int>>,
    val ticketPesos: List<List<Int>>,
    val discountFrom: String,
    val halfForAllFrom: String?,
    val halving: Halving,
)

/** How an operator rounds half a fare. */
public enum class Halving {
    /** The card's to the centavo, the ticket's up to a whole peso. */
    CardExactTicketUp,

    /** Both down to a whole peso. */
    WholePesosDown,
}
