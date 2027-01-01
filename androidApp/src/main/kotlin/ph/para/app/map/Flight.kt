package ph.para.app.map

import ph.para.shared.model.LngLat
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asinh
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.tan

/** MapLibre's own on the web: how far out a flight goes, and how many screens it passes a second. */
private const val CURVE = 1.42
private const val SCREENS_PER_SECOND = 1.2

private const val TILE_DP = 512.0
private const val HALF_TURN = 180.0
private const val MS_PER_SECOND = 1000

/** Nearer than this, in dp, there is nowhere to fly to, only closer or farther. */
private const val LEAST_APART_DP = 1e-3

/** Android's MapLibre wants to be told at least this. */
private const val LEAST_MS = 1

/** The longest a flight takes, as on the website (flight.ts). A farther one goes the same way, faster. */
private const val FLIGHT_LIMIT_MS = 2000

/** How long a flight takes: its own time, and no longer than the limit. See [freeFlightMs]. */
internal fun flightMs(
    from: LngLat,
    fromZoom: Double,
    to: LngLat,
    toZoom: Double,
    screenDp: Double,
): Int = min(FLIGHT_LIMIT_MS, freeFlightMs(from, fromZoom, to, toZoom, screenDp))

/**
 * How long a flight left to itself takes, as MapLibre works it out on the web by van Wijk's optimal path. On
 * Android it has to be told.
 *
 * @param screenDp the longer side of the map.
 */
internal fun freeFlightMs(
    from: LngLat,
    fromZoom: Double,
    to: LngLat,
    toZoom: Double,
    screenDp: Double,
): Int {
    val world = TILE_DP * 2.0.pow(fromZoom)
    val apart = hypot((to.lng - from.lng) / (2 * HALF_TURN), mercator(to) - mercator(from)) * world
    val endScreen = screenDp / 2.0.pow(toZoom - fromZoom)
    val length =
        if (apart < LEAST_APART_DP) {
            abs(ln(endScreen / screenDp)) / CURVE
        } else {
            val square = CURVE.pow(2)

            fun lean(
                here: Double,
                sign: Int,
            ): Double {
                val grown = endScreen.pow(2) - screenDp.pow(2) + sign * (square * apart).pow(2)
                return -asinh(grown / (2 * here * square * apart))
            }
            (lean(endScreen, sign = -1) - lean(screenDp, sign = 1)) / CURVE
        }
    return max(LEAST_MS, (length / SCREENS_PER_SECOND * MS_PER_SECOND).roundToInt())
}

/** How far down the world a latitude is, from nought to one. */
internal fun mercator(at: LngLat): Double = (1 - asinh(tan(Math.toRadians(at.lat))) / PI) / 2
