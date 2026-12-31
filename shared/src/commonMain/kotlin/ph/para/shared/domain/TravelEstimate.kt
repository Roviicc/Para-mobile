package ph.para.shared.domain

import ph.para.shared.model.Vehicle
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max

/** A ride's estimated minutes. */
public data class TravelEstimate(
    val low: Int,
    val high: Int,
)

/**
 * How fast a vehicle moves through Metro Manila's traffic, from the slow hour to a free road, and
 * how long it stands at a stop. Para's own guesses, not measured.
 */
private class Pace(
    val slowKmh: Int,
    val fastKmh: Int,
    val minutesAtStop: Double,
)

private const val SHORT_STOP_MINUTES = 0.5
private const val LONG_STOP_MINUTES = 1.0

private val JEEP_PACE = Pace(slowKmh = 12, fastKmh = 25, SHORT_STOP_MINUTES)
private val BUS_PACE = Pace(slowKmh = 12, fastKmh = 30, SHORT_STOP_MINUTES)
private val UV_EXPRESS_PACE = Pace(slowKmh = 15, fastKmh = 35, SHORT_STOP_MINUTES)
private val LRT_PACE = Pace(slowKmh = 35, fastKmh = 45, SHORT_STOP_MINUTES)
private val MRT_PACE = Pace(slowKmh = 30, fastKmh = 40, SHORT_STOP_MINUTES)
private val FERRY_PACE = Pace(slowKmh = 10, fastKmh = 15, LONG_STOP_MINUTES)
private val CAROUSEL_PACE = Pace(slowKmh = 20, fastKmh = 35, LONG_STOP_MINUTES)

private fun paceOf(vehicle: Vehicle): Pace =
    when (vehicle) {
        Vehicle.Jeepney, Vehicle.EJeep -> JEEP_PACE
        Vehicle.Bus -> BUS_PACE
        Vehicle.UvExpress -> UV_EXPRESS_PACE
        Vehicle.Lrt1, Vehicle.Lrt2 -> LRT_PACE
        Vehicle.Mrt3 -> MRT_PACE
        Vehicle.Ferry -> FERRY_PACE
        Vehicle.EdsaCarousel -> CAROUSEL_PACE
    }

private const val STEP_MINUTES = 5
private const val MINUTES_PER_HOUR = 60
private const val METRES_PER_KM = 1000

/**
 * A ride's time: its length at the vehicle's pace, and a wait at each stop it passes, rounded out
 * to whole steps of five minutes. Never under one step, and never a single number.
 */
public fun estimateTravel(
    vehicle: Vehicle,
    metres: Double,
    stops: Int,
): TravelEstimate {
    val km = max(0.0, metres) / METRES_PER_KM
    val pace = paceOf(vehicle)
    val waits = max(0, stops) * pace.minutesAtStop
    val fastest = (km / pace.fastKmh * MINUTES_PER_HOUR + waits) / STEP_MINUTES
    val slowest = (km / pace.slowKmh * MINUTES_PER_HOUR + waits) / STEP_MINUTES
    val low = max(STEP_MINUTES, floor(fastest).toInt() * STEP_MINUTES)
    return TravelEstimate(
        low = low,
        high = max(low + STEP_MINUTES, ceil(slowest).toInt() * STEP_MINUTES),
    )
}
