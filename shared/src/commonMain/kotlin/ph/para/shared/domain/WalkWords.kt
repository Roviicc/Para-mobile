package ph.para.shared.domain

import kotlin.math.max
import kotlin.math.roundToInt

private const val ROUND_TO_M = 10
private const val METRES_PER_KM = 1000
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
    val tenths = tenthsOf(distanceM / METRES_PER_KM)
    return "${tenths / TENTHS}.${tenths % TENTHS} km"
}

/** A ride's length in kilometres to one place, as a trip's card writes it: "9.3km". */
internal fun kilometres(metres: Double): String {
    val tenths = if (metres >= 1) tenthsOf(metres / METRES_PER_KM) else 0
    return "${tenths / TENTHS}.${tenths % TENTHS}km"
}

/** The bits of a number that are its digits, and where the point falls among them. */
private const val DIGIT_BITS = 52
private const val EXPONENT_BITS = 0x7ff
private const val EXPONENT_OF_ONE = 1023

/**
 * The tenths in a number from a half up, the last rounded as JavaScript's `toFixed` rounds it: from
 * the number as it is stored. 1.15 is stored as a little under, so it has 11 tenths, not 12.
 */
private fun tenthsOf(number: Double): Long {
    val bits = number.toRawBits()
    val exponent = ((bits shr DIGIT_BITS).toInt() and EXPONENT_BITS) - EXPONENT_OF_ONE
    val one = 1L shl DIGIT_BITS
    val digits = (bits and (one - 1)) or one
    val fraction = DIGIT_BITS - exponent
    return (digits * TENTHS + (1L shl (fraction - 1))) shr fraction
}
