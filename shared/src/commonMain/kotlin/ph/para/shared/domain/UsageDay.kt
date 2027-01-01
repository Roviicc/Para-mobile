package ph.para.shared.domain

import ph.para.shared.model.DayCounts
import ph.para.shared.model.FirstDay
import ph.para.shared.model.ManilaDay
import ph.para.shared.model.MapTiming
import ph.para.shared.model.ThisOpen
import ph.para.shared.model.UsageLog
import ph.para.shared.model.UsageNote

/*
 * The day that is being counted: when one begins, and when it is over and becomes a note.
 */

private const val MOST_UNSENT = 7
private const val OLDEST_UNSENT_DAYS = 30

/**
 * The app came to the front.
 *
 * @param version the app's, `0.1.0`.
 * @param isNewOpen it was started afresh, or had been away long enough. The first of a day always is.
 * @param isFreshStart its map has to be loaded anew.
 */
public fun UsageLog.opened(
    today: ManilaDay,
    version: String,
    isNewOpen: Boolean,
    isFreshStart: Boolean,
): UsageLog {
    val log = onDay(today, version)
    return log.count { counts ->
        val opened = if (isNewOpen || counts.opens == 0) counts.withOneMoreOpen() else counts
        if (isFreshStart) opened.copy(mapTiming = opened.mapTiming.afterAFreshStart()) else opened
    }
}

/** The commuter did something. An app left open past midnight has its new day's first open then. */
public fun UsageLog.used(
    today: ManilaDay,
    version: String,
): UsageLog =
    if (counting?.goesOn(today) == true) {
        this
    } else {
        opened(today, version, isNewOpen = true, isFreshStart = false)
    }

/** Makes the day being counted into a note, if it is over, and lets go of what is too old to send. */
public fun UsageLog.withDayOver(today: ManilaDay): UsageLog {
    val over = counting?.takeIf { it.day < today }
    val notes = if (over == null) unsent else unsent + over.withSearchEnded().toNote()
    return copy(
        counting = counting.takeIf { over == null },
        unsent =
            notes
                .filter { it.day >= today.plusDays(-OLDEST_UNSENT_DAYS) }
                .sortedBy { it.day }
                .takeLast(MOST_UNSENT),
    )
}

/** The same, with the day being counted changed. Without one, nothing is. */
internal fun UsageLog.count(change: (DayCounts) -> DayCounts): UsageLog =
    copy(counting = counting?.let(change))

/**
 * With today being counted. A day that is over is made into a note first. One too far ahead came of
 * a clock that was wrong, and is dropped, as its note would be refused. What it was the first of,
 * today is then.
 */
private fun UsageLog.onDay(
    today: ManilaDay,
    version: String,
): UsageLog {
    if (counting?.goesOn(today) == true) return this
    val log = withDayOver(today)
    val dropped = log.counting
    val isFirstDay = !log.hasOpenedBefore || dropped?.firstDay != null
    val isWeekFirst = log.isFirstIn(today) || dropped?.isWeekFirst == true
    return log.copy(
        counting =
            DayCounts(
                day = today,
                version = version,
                isWeekFirst = isWeekFirst,
                firstDay = FirstDay.Nothing.takeIf { isFirstDay },
            ),
        hasOpenedBefore = true,
        lastWeek = if (isWeekFirst) today.monday else log.lastWeek,
    )
}

/** A clock put back over midnight goes on with the day it was, as the one before has its note. */
private fun DayCounts.goesOn(today: ManilaDay): Boolean = day == today || day == today.plusDays(1)

/**
 * A mark further ahead than a clock put back by a day came of a wrong clock, and says nothing. Such a
 * phone may count a week twice, where keeping the mark would leave it out until the mark's own week.
 */
private fun UsageLog.isFirstIn(today: ManilaDay): Boolean {
    val last = lastWeek ?: return true
    return today.monday > last || last > today.plusDays(1)
}

private fun DayCounts.withOneMoreOpen(): DayCounts {
    val isCounted = opens < MOST_A_DAY
    return copy(
        opens = if (isCounted) opens + 1 else opens,
        thisOpen = ThisOpen(isCounted),
    )
}

private fun MapTiming.afterAFreshStart(): MapTiming =
    if (this == MapTiming.NotStarted) MapTiming.Running else MapTiming.Over

private fun DayCounts.toNote(): UsageNote =
    UsageNote(
        day = day,
        version = version,
        opens = opens,
        opensOffline = opensOffline,
        trips = trips,
        tripsShort = tripsShort,
        searches = searches,
        searchesNone = searchesNone,
        nearEmpty = nearEmpty,
        refused = refused,
        isStale = isStale,
        isWeekFirst = isWeekFirst,
        mapLoad = mapLoad,
        firstDay = firstDay,
    )
