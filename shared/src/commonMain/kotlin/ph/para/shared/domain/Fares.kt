package ph.para.shared.domain

import ph.para.shared.model.Direction
import ph.para.shared.model.RailLine
import ph.para.shared.model.TransportMode
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

private const val METRES_PER_KM = 1000
private const val CENTAVOS_PER_PESO = 100
private const val ROUND_TO_CENTAVOS = 25

/** What is left of a road fare after the 20% off for students, seniors and PWDs. */
private const val DISCOUNTED_PART = 0.8

private const val MANILA_HOURS_AHEAD = 8
private const val DATE_LENGTH = 10

/** The day it is in Manila, `YYYY-MM-DD`. A fare changes at Manila's midnight. */
public fun manilaDate(at: Instant): String =
    (at + MANILA_HOURS_AHEAD.hours).toString().take(DATE_LENGTH)

/** One ride's fares, as the cards write them. */
public data class Fare(
    val regular: String,
    val discounted: String,
)

/** What a ride costs, by the tables it is given. */
public class Fares(
    private val tables: FareTables = FaresInCode,
) {
    /**
     * A ride's fare on a direction: a train's by the stations it runs between, as the timeline
     * names them, any other's by its metres. Null when nothing prices it.
     */
    public fun ofRide(
        direction: Direction,
        metres: Double,
        from: String?,
        to: String?,
        date: String,
    ): Fare? =
        railLineOf(direction)?.let { byStation(it, from, to, date) }
            ?: byDistance(direction.route.mode, metres, date)

    /**
     * The fare for `metres` by road. Nobody has published whether a part of a kilometre counts, so
     * it is a range, from not counting it to counting it whole.
     */
    public fun byDistance(
        mode: TransportMode,
        metres: Double,
        date: String,
    ): Fare? {
        val rule = tables.roadRules(mode).lastOrNull { it.from <= date } ?: return null
        val km = metres / METRES_PER_KM
        val low = exactCentavos(floor(km).toInt(), rule)
        val high = exactCentavos(ceil(km).toInt(), rule)
        return Fare(
            regular = pesoRange(rounded(low.toDouble()), rounded(high.toDouble())),
            // Taken before the rounding, as LTFRB's guides have it.
            discounted =
                pesoRange(rounded(low * DISCOUNTED_PART), rounded(high * DISCOUNTED_PART)),
        )
    }

    /**
     * The fare between two stations of a train line, by any of their names: a range from the beep
     * card's to the single journey ticket's. Null for a station the line does not have, for the
     * same one twice, and for a date before the tables start.
     */
    public fun byStation(
        line: RailLine,
        from: String?,
        to: String?,
        date: String,
    ): Fare? {
        val start = from?.let { stationIndex(line, it) }
        val end = to?.let { stationIndex(line, it) }
        if (start == null || end == null || start == end) return null
        return tables.railTable(line).takeIf { it.isInForce(date) }?.fareBetween(start, end, date)
    }
}

/** Whether both fares, the regular and the discounted, are known on `date`. */
private fun RailFareTable.isInForce(date: String): Boolean =
    date >= discountFrom && (from == null || date >= from)

private fun RailFareTable.fareBetween(
    start: Int,
    end: Int,
    date: String,
): Fare {
    val card = cardPesos[start][end]
    val ticket = ticketPesos[start][end]
    val discounted = halfFare(card, ticket, halving)
    val isHalfForAll = halfForAllFrom != null && date >= halfForAllFrom
    val full = pesoRange(card * CENTAVOS_PER_PESO, ticket * CENTAVOS_PER_PESO)
    return Fare(regular = if (isHalfForAll) discounted else full, discounted = discounted)
}

private fun exactCentavos(
    km: Int,
    rule: RoadFareRule,
): Int = rule.minimumCentavos + rule.centavosPerKm * max(0, km - rule.minimumKm)

private fun rounded(centavos: Double): Int =
    (centavos / ROUND_TO_CENTAVOS).roundToInt() * ROUND_TO_CENTAVOS

private fun halfFare(
    cardPesos: Int,
    ticketPesos: Int,
    halving: Halving,
): String =
    when (halving) {
        Halving.CardExactTicketUp -> {
            pesoRange(
                cardPesos * CENTAVOS_PER_PESO / 2,
                (ticketPesos + 1) / 2 * CENTAVOS_PER_PESO,
            )
        }

        Halving.WholePesosDown -> {
            pesoRange(cardPesos / 2 * CENTAVOS_PER_PESO, ticketPesos / 2 * CENTAVOS_PER_PESO)
        }
    }
