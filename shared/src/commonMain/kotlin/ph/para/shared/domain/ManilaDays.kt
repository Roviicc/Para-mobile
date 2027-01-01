package ph.para.shared.domain

import ph.para.shared.model.ManilaDay
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

private val MANILA_AHEAD = 8.hours
private const val DAYS_IN_A_WEEK = 7

/** The day it is in Manila. */
public fun manilaDay(at: Instant): ManilaDay = ManilaDay(manilaDate(at))

/** Manila's midnight, as the day begins. */
internal val ManilaDay.startsAt: Instant
    get() = Instant.parse("${date}T00:00:00Z") - MANILA_AHEAD

internal fun ManilaDay.plusDays(count: Int): ManilaDay = manilaDay(startsAt + count.days)

/** The Monday of the day's week. */
internal val ManilaDay.monday: ManilaDay
    get() {
        // 5 January 1970 was a Monday.
        val sinceAMonday = (startsAt - ManilaDay("1970-01-05").startsAt).inWholeDays
        return plusDays(-sinceAMonday.mod(DAYS_IN_A_WEEK))
    }
