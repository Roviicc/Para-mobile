package ph.para.shared.domain

import kotlin.time.Duration.Companion.days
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

/** After this long without hearing from the site, a map's routes and fares may well have changed. */
private val TOO_OLD_AFTER = 14.days

/**
 * Whether a copy of the map is too old to be shown without a warning: nobody has been able to say
 * for two weeks that it is still the newest. One that was checked since is not, however long ago it
 * was published, as its date moves only when a route does.
 *
 * @param checkedAt when the site last said that the copy is its newest. Null when that is not
 *   known, and then the day it was published is all there is to go by.
 */
public fun isMapTooOld(
    publishedAt: String,
    checkedAt: Instant?,
    now: Instant,
): Boolean {
    val lastKnownNew = checkedAt ?: Instant.parseOrNull(publishedAt) ?: return false
    return now - lastKnownNew >= TOO_OLD_AFTER
}

/** Whether `one` was published before `other`. False when either date can't be read. */
public fun isPublishedBefore(
    one: String,
    other: String,
): Boolean {
    val first = Instant.parseOrNull(one) ?: return false
    val second = Instant.parseOrNull(other) ?: return false
    return first < second
}
