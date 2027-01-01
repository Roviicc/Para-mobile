package ph.para.shared.domain

import ph.para.shared.model.Direction
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

private const val METRES_PER_KM = 1000
private const val WHOLE_PERCENT = 100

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

/** What a ride costs. A ride with no fare has none of these. */
public sealed interface RideFare {
    /** Nobody pays for it. */
    public data object Free : RideFare

    public data class Pesos(
        val fare: Fare,
    ) : RideFare
}

/**
 * A ride to price: on a line priced by its stations by those alone, and on any other by its metres.
 *
 * @property mode the published files' word for it.
 * @property line the route's line, `LRT-1`, or null for a route of no line.
 * @property from the station it starts at, as the map names it. Null where there is none.
 * @property date the day of the ride in Manila.
 */
public data class PricedRide(
    val mode: String,
    val line: String?,
    val metres: Double,
    val from: String?,
    val to: String?,
    val date: String,
)

/** What a ride costs, by the tables it is given. Equal to any other with the same tables. */
public data class Fares(
    private val tables: FareTables,
) {
    /**
     * A ride's fare on a direction, between two places as the timeline names them. Null when
     * nothing prices it.
     */
    public fun ofRide(
        direction: Direction,
        metres: Double,
        from: String?,
        to: String?,
        date: String,
    ): RideFare? {
        val route = direction.route
        return of(PricedRide(route.mode.code, route.routeCode, metres, from, to, date))
    }

    /** What the ride costs, or null when nothing prices it. */
    public fun of(ride: PricedRide): RideFare? {
        if (tables.isFree(ride.mode)) return RideFare.Free
        val stations = ride.line?.let(tables::stationFares)
        val fare =
            if (stations != null) {
                // Never by its metres, even where its stations say nothing.
                byStation(stations, ride)
            } else {
                byDistance(ride)
            }
        return fare?.let(RideFare::Pesos)
    }

    /**
     * Nobody has published whether a part of a kilometre counts, so the fare is a range, from not
     * counting it to counting it whole.
     */
    private fun byDistance(ride: PricedRide): Fare? {
        val rule =
            tables.distanceRules(ride.mode).lastOrNull { it.from <= ride.date } ?: return null
        val km = ride.metres / METRES_PER_KM
        val range = { percent: Int ->
            pesoRange(
                rule.centavosFor(floor(km).toLong(), percent),
                rule.centavosFor(ceil(km).toLong(), percent),
            )
        }
        return Fare(
            regular = range(WHOLE_PERCENT),
            discounted = range(WHOLE_PERCENT - rule.discountPercent),
        )
    }
}

/** From the beep card's fare to the single journey ticket's. */
private fun byStation(
    line: StationFares,
    ride: PricedRide,
): Fare? {
    val table = line.tables.lastOrNull { it.from <= ride.date } ?: return null
    val start = line.indexOf(ride.from) ?: return null
    val end = line.indexOf(ride.to) ?: return null
    val regular = table.regular.between(start, end)
    val discounted = table.discounted.between(start, end)
    return if (regular == null || discounted == null) null else Fare(regular, discounted)
}

/** Where a station sits on the line, by any of its names, or null when it is not on it. */
private fun StationFares.indexOf(name: String?): Int? {
    val key = name?.let(::stationKey) ?: return null
    return stations
        .indexOfFirst { names -> names.any { stationKey(it) == key } }
        .takeIf { it >= 0 }
}

private fun StationPrices.between(
    start: Int,
    end: Int,
): String? {
    val low = card[start][end] ?: return null
    val high = ticket[start][end] ?: return null
    return pesoRange(low, high)
}

/** `percent` of the fare for so many kilometres. The share is taken first, then rounded once. */
private fun DistanceFareRule.centavosFor(
    km: Long,
    percent: Int,
): Int {
    val full = minimumCentavos + centavosPerKm * max(0, km - minimumKm)
    // In whole numbers, so that a half is a half and goes up.
    val unit = WHOLE_PERCENT.toLong() * roundToCentavos
    return ((2 * full * percent + unit) / (2 * unit) * roundToCentavos).toInt()
}
