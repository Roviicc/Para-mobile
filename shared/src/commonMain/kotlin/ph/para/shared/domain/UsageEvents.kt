package ph.para.shared.domain

import ph.para.shared.model.ManilaDay
import ph.para.shared.model.UsageEvent
import ph.para.shared.model.UsageLog

/**
 * What the phone keeps once this has happened. With the counts turned off, what it did before.
 *
 * @param version the app's, `0.1.0`.
 */
public fun UsageLog.after(
    event: UsageEvent,
    today: ManilaDay,
    version: String,
): UsageLog {
    if (isOff) return this
    return when (event) {
        is UsageEvent.Opened -> opened(today, version, event.isNewOpen, event.isFreshStart)

        UsageEvent.Used -> used(today, version)

        // Nothing of its own. It is when the map's last confirmation is noted.
        UsageEvent.Left -> this

        UsageEvent.TripLookedUp -> lookedUpTrip()

        UsageEvent.TripClosedEarly -> closedTripEarly()

        UsageEvent.RoutesSeen -> sawRoutes()

        is UsageEvent.Searched -> searched(event.outcome)

        UsageEvent.SearchEnded -> endedSearch()

        UsageEvent.NoneNear -> foundNoneNear()

        UsageEvent.Unanswered -> unanswered()

        UsageEvent.Refused -> refused(today)

        is UsageEvent.MapTimed -> timedMap(event.load)
    }
}

/**
 * With the counts turned off, or on again. Neither leaves anything of the days before but the two
 * marks, so that counts turned on again have no second first day, nor a week's first twice.
 */
internal fun UsageLog.turned(isOn: Boolean): UsageLog {
    val isSoAlready = isOn == !isOff
    return if (isSoAlready) {
        this
    } else {
        UsageLog(hasOpenedBefore = hasOpenedBefore, lastWeek = lastWeek, isOff = !isOn)
    }
}
