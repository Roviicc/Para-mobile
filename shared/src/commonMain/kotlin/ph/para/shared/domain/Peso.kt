package ph.para.shared.domain

private const val CENTAVOS = 100

/** `₱14`, `₱18.50`. */
public fun peso(centavos: Int): String {
    val part = centavos % CENTAVOS
    val whole = "₱${centavos / CENTAVOS}"
    return if (part == 0) whole else "$whole.${part.toString().padStart(2, '0')}"
}

/**
 * `₱26` or `₱26–28`, in whole pesos, as the cards write every fare. The low end is rounded down and
 * the high end up, so the range still holds the fare.
 */
public fun pesoRange(
    lowCentavos: Int,
    highCentavos: Int,
): String {
    val low = lowCentavos / CENTAVOS
    val high = (highCentavos + CENTAVOS - 1) / CENTAVOS
    return if (low == high) "₱$low" else "₱$low–$high"
}
