package ph.para.shared.domain

/**
 * The fares in force, by date, in centavos.
 *
 * [Fares] asks nothing else, so the rules that read the tables don't know where they came from.
 * The modes and the lines are the published files' own words, `jeepney` and `LRT-1`, so that one
 * priced for the first time needs no change here.
 *
 * A date is a day in Manila, `YYYY-MM-DD` ([manilaDate]).
 */
public interface FareTables {
    /** Whether nobody pays for the mode. */
    public fun isFree(mode: String): Boolean

    /** A line's fares from station to station. Null for a line that is not priced so. */
    public fun stationFares(line: String): StationFares?

    /** The rules that price a mode by distance, the newest last. Empty when none does. */
    public fun distanceRules(mode: String): List<DistanceFareRule>
}

/** No fares at all, so that every ride says it has none. */
public object NoFareTables : FareTables {
    override fun isFree(mode: String): Boolean = false

    override fun stationFares(line: String): StationFares? = null

    override fun distanceRules(mode: String): List<DistanceFareRule> = emptyList()
}

/**
 * A minimum for the first kilometres, then an amount for each after.
 *
 * @property from the first day it applies.
 * @property discountPercent what students, seniors and PWDs are let off.
 * @property roundToCentavos a fare is rounded to the nearest multiple of this, a half up.
 */
public data class DistanceFareRule(
    val from: String,
    val minimumCentavos: Int,
    val minimumKm: Int,
    val centavosPerKm: Int,
    val discountPercent: Int,
    val roundToCentavos: Int,
)

/**
 * A line's fares from station to station.
 *
 * @property stations each station's names, the map's own first. Its place here is its row and its
 *   column in every grid of [tables].
 * @property tables the newest last.
 */
public data class StationFares(
    val stations: List<List<String>>,
    val tables: List<StationFareTable>,
)

/** @property from the first day of these prices, regular and discounted together. */
public data class StationFareTable(
    val from: String,
    val regular: StationPrices,
    val discounted: StationPrices,
)

/**
 * A row for each station ridden from and a column for each ridden to, null where there is no ride.
 *
 * @property card a beep card's.
 * @property ticket a single journey ticket's, which is the same or more.
 */
public data class StationPrices(
    val card: List<List<Int?>>,
    val ticket: List<List<Int?>>,
)
