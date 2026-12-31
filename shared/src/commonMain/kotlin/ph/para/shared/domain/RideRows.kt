package ph.para.shared.domain

/**
 * The rows of a timeline outside a ride picked on it, which stand off the rail and are pale on the
 * map: those above the higher pick and under the lower, the rows past the trip's ends too. On a
 * loop a ride goes round from an end above its start, and leaves out the rows between the two.
 */
internal fun rowsOutsideRide(
    timeline: Timeline,
    isLoop: Boolean,
    startId: String?,
    end: RideEnd,
): Set<String> {
    // Only the trip's own ends picked: the whole ride.
    if (startId == null && end !is RideEnd.Row) return emptySet()
    val placeOf = placesOfRows(timeline)
    val destination = timeline.between.size
    val start = if (startId == null) ORIGIN else placeOf[startId]
    val last =
        when (end) {
            is RideEnd.Row -> placeOf[end.id]
            RideEnd.From -> if (isLoop) destination else ORIGIN
            RideEnd.To -> destination
        }
    // A row of another trip's: the whole ride too.
    if (start == null || last == null) return emptySet()
    val isOutside: (Int) -> Boolean =
        if (isLoop && last < start) {
            { it in last + 1 until start }
        } else {
            { it !in minOf(start, last)..maxOf(start, last) }
        }
    return placeOf.filterValues(isOutside).keys
}

private const val ORIGIN = -1

/**
 * Where each row lies: 0 and on between the ends. The Start is -1 with the rows before it under it,
 * and the End is the rows' count, with those after it over it. The two ends are no rows here.
 */
private fun placesOfRows(timeline: Timeline): Map<String, Int> {
    val (before, between, after) = Triple(timeline.before, timeline.between, timeline.after)
    return before.mapIndexed { i, row -> row.id to ORIGIN - before.size + i }.toMap() +
        after.mapIndexed { i, row -> row.id to between.size + 1 + i } +
        between.mapIndexed { i, row -> row.id to i }
}
