package ph.para.shared.domain

import ph.para.shared.model.DayCounts
import ph.para.shared.model.FirstDay
import ph.para.shared.model.ManilaDay
import ph.para.shared.model.SearchOutcome
import ph.para.shared.model.UsageLog

/*
 * A day's usage counts, by the definitions in Para's `.scratch/kpi/spec.md`. Each function takes
 * what the phone keeps and gives what it keeps next. None is handed a trip, a place or a word: only
 * that something happened.
 *
 * What happens while no day is being counted is dropped. An open begins a day.
 */

internal const val MOST_A_DAY = 20
private const val MOST_REFUSED_A_DAY = 50

/** The site was asked for the map in this open, and nothing answered at all. */
public fun UsageLog.unanswered(): UsageLog =
    count {
        if (!it.thisOpen.isCounted || it.thisOpen.isOffline) return@count it
        it.copy(
            opensOffline = it.opensOffline + 1,
            thisOpen = it.thisOpen.copy(isOffline = true),
        )
    }

/** No route was near the commuter in this open. */
public fun UsageLog.foundNoneNear(): UsageLog =
    count {
        if (!it.thisOpen.isCounted || it.thisOpen.isNearEmpty) return@count it
        it.copy(
            nearEmpty = it.nearEmpty + 1,
            thisOpen = it.thisOpen.copy(isNearEmpty = true),
        )
    }

/** A trip's card was up for long enough to be read. */
public fun UsageLog.lookedUpTrip(): UsageLog =
    count {
        it.copy(
            trips = it.trips.oneMore(),
            firstDay = it.firstDay?.let { FirstDay.Trip },
        )
    }

/** A trip was closed before that. */
public fun UsageLog.closedTripEarly(): UsageLog =
    count { it.copy(tripsShort = it.tripsShort.oneMore()) }

/** A list of routes was up for long enough to be read. Only a phone's first day tells. */
public fun UsageLog.sawRoutes(): UsageLog =
    count { counts ->
        counts.copy(firstDay = counts.firstDay?.let { maxOf(it, FirstDay.Routes) })
    }

/** How the open search stands. Each time in place of the last, but that a pick is never undone. */
public fun UsageLog.searched(outcome: SearchOutcome): UsageLog =
    count { if (it.search == SearchOutcome.Picked) it else it.copy(search = outcome) }

/** The search was closed, or another begins. */
public fun UsageLog.endedSearch(): UsageLog = count(DayCounts::withSearchEnded)

/** Para's servers said that they are asked too much. In the background it may not be the day's. */
public fun UsageLog.refused(today: ManilaDay): UsageLog =
    count {
        val isToday = it.day == today
        if (isToday) it.copy(refused = it.refused.oneMore(MOST_REFUSED_A_DAY)) else it
    }

/** Both stop together at the ceiling, so that a capped day keeps its share of empty searches. */
internal fun DayCounts.withSearchEnded(): DayCounts {
    if (search == null || searches == MOST_A_DAY) return copy(search = null)
    val isNone = search == SearchOutcome.Nothing
    return copy(
        searches = searches + 1,
        searchesNone = if (isNone) searchesNone + 1 else searchesNone,
        search = null,
    )
}

private fun Int.oneMore(atMost: Int = MOST_A_DAY): Int = (this + 1).coerceAtMost(atMost)
