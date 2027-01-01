package ph.para.shared.domain

import kotlin.time.Instant

/**
 * How many whole days ago the map was published. The index's date moves only when its content does,
 * so this is the age of what is on the map, not of the last time the phone asked.
 *
 * Nought when the phone's clock is behind. Null when the date can't be read.
 */
public fun daysSincePublished(
    publishedAt: String,
    now: Instant,
): Int? {
    val published = Instant.parseOrNull(publishedAt) ?: return null
    return (now - published).inWholeDays.coerceAtLeast(0).toInt()
}
