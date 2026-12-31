package ph.para.shared.domain

import kotlin.math.max
import kotlin.math.roundToInt

private const val ROUND_TO_M = 10
private const val METRES_PER_KM = 1000
private const val TENTH_OF_A_KM = 100
private const val TENTHS = 10

/** A walking pace of about 4.8 km/h. */
private const val WALK_M_PER_MIN = 80

/** A walk's straight-line metres to the nearest 10, never under 10, so "about" is honest. */
public fun roundedWalkM(distanceM: Double): Int =
    max(ROUND_TO_M, (distanceM / ROUND_TO_M).roundToInt() * ROUND_TO_M)

/** Whole minutes to walk so many metres, never under one. */
public fun walkMinutes(metres: Double): Int = max(1, (metres / WALK_M_PER_MIN).roundToInt())

/** How far a place is: "850 m", then kilometres to one place, "2.1 km". */
public fun distanceInWords(distanceM: Double): String {
    val metres = roundedWalkM(distanceM)
    if (metres < METRES_PER_KM) return "$metres m"
    val tenths = (distanceM / TENTH_OF_A_KM).roundToInt()
    return "${tenths / TENTHS}.${tenths % TENTHS} km"
}
