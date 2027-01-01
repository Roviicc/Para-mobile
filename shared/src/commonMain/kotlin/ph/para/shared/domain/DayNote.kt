package ph.para.shared.domain

import ph.para.shared.model.DayCounts
import ph.para.shared.model.UsageNote

/** What is sent of a day. The rest of what is kept of it only helps to count. */
internal fun DayCounts.toNote(): UsageNote =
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
