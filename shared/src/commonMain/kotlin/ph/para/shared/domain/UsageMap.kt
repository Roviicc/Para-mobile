package ph.para.shared.domain

import ph.para.shared.model.MapLoad
import ph.para.shared.model.MapTiming
import ph.para.shared.model.UsageLog
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** How the map's first load of the day went, or null for one that was left too soon to say. */
public fun UsageLog.timedMap(load: MapLoad?): UsageLog =
    count {
        if (it.mapTiming != MapTiming.Running) return@count it
        it.copy(mapLoad = load, mapTiming = MapTiming.Over)
    }

/**
 * When the site last confirmed the phone's map, for whether the day ends with a stale one. One after
 * the day's end says nothing of the day. Null when it never did.
 */
public fun UsageLog.confirmedMap(at: Instant?): UsageLog =
    count {
        val end = it.day.plusDays(1).startsAt
        if (at == null || at >= end) it else it.copy(isStale = end - at > TOO_OLD_AFTER)
    }

/** The size of a map that was drawn. */
@Suppress("MagicNumber") // Each is the seconds its answer is named for.
public fun mapLoadOf(drawnAfter: Duration): MapLoad =
    when {
        drawnAfter <= 2.seconds -> MapLoad.Within2
        drawnAfter <= 4.seconds -> MapLoad.Within4
        drawnAfter <= 8.seconds -> MapLoad.Within8
        drawnAfter <= 15.seconds -> MapLoad.Within15
        drawnAfter <= LONGEST_MAP_LOAD -> MapLoad.Within30
        else -> MapLoad.NotDrawn
    }

/** A map not drawn by now counts as not drawn. */
public val LONGEST_MAP_LOAD: Duration = 30.seconds

private val TOO_SOON_TO_SAY = 4.seconds

/** For a map that was left undrawn. Null when that was too soon to say anything of it. */
public fun mapLoadLeftAfter(waited: Duration): MapLoad? =
    MapLoad.NotDrawn.takeIf { waited >= TOO_SOON_TO_SAY }
