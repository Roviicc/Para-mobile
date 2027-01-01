package ph.para.app.trip

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ph.para.app.R
import ph.para.app.design.ParaColors
import ph.para.app.map.TripMark
import ph.para.app.map.lineLookOf
import ph.para.shared.domain.Fares
import ph.para.shared.domain.RowStop
import ph.para.shared.domain.Trip
import ph.para.shared.domain.TripCard
import ph.para.shared.domain.lineAsRidden
import ph.para.shared.domain.loopTip
import ph.para.shared.domain.manilaDate
import ph.para.shared.domain.tripCard
import ph.para.shared.model.CommuterWhere
import ph.para.shared.model.Direction
import ph.para.shared.model.LngLat
import ph.para.shared.model.PublishedMap
import kotlin.time.Clock

/**
 * An open trip, worked out from its direction.
 *
 * @property stops every place on it but its ends, where the map marks them.
 * @property endAt null on a loop, which comes back to where it starts.
 */
internal class OpenTrip(
    val direction: Direction,
    val card: TripCard,
    val line: List<LngLat>,
    val stops: List<RowStop>,
    val startAt: LngLat?,
    val endAt: LngLat?,
)

/**
 * The trip a direction makes, or null until it is worked out. Once its full line is read it is
 * worked out again, and the one before stays until then.
 *
 * @param fares null until they are read. The trip waits for them.
 * @param where the commuter, for where a loop's trip starts. It is asked for as the trip opens.
 */
@Composable
internal fun rememberTrip(
    direction: Direction?,
    map: PublishedMap?,
    fares: Fares?,
    where: CommuterWhere?,
): OpenTrip? {
    // Each loop's start, chosen once as it opens, so that nothing moves under the rider.
    val tips = remember { mutableMapOf<String, String?>() }
    val trip by produceState<OpenTrip?>(null, direction, map, fares) {
        if (direction == null || map == null || fares == null) {
            value = null
            return@produceState
        }
        value =
            withContext(Dispatchers.Default) {
                val isLoop = direction.route.isLoop
                val tip =
                    tips.getOrPut(direction.id) {
                        if (isLoop) loopTip(direction, map, where, openedFrom = null) else null
                    }
                openTrip(direction, map, fares, tip)
            }
    }
    return trip?.takeIf { it.direction.id == direction?.id }
}

private fun openTrip(
    direction: Direction,
    map: PublishedMap,
    fares: Fares,
    tip: String?,
): OpenTrip {
    val trip = Trip(direction, map, tip)
    return OpenTrip(
        direction = direction,
        card = tripCard(trip, map, fares, manilaDate(Clock.System.now())),
        line = lineAsRidden(direction, map.hotspots),
        stops = trip.rowStops + trip.stopsBeyond,
        startAt = trip.startAt,
        endAt = trip.endAt,
    )
}

/** What the map marks of it: each stop in the line's colour, and the two ends in their own. */
@Composable
internal fun tripMarks(trip: OpenTrip?): List<TripMark> {
    if (trip == null || trip.line.isEmpty()) return emptyList()
    val look = lineLookOf(trip.card.livery)
    val start = stringResource(R.string.trip_start_at, trip.card.from)
    val end = stringResource(R.string.trip_end_at, trip.card.to)
    val stops =
        trip.stops.map {
            TripMark(it.at, it.label, color = look.line, ink = look.arrow, isAnEnd = false)
        }
    return stops +
        listOfNotNull(
            trip.startAt?.let { endMark(it, start, ParaColors.tripStart) },
            trip.endAt?.let { endMark(it, end, ParaColors.tripEnd) },
        )
}

private fun endMark(
    at: LngLat,
    words: String,
    color: Color,
) = TripMark(at, words, color, ink = ParaColors.textOnFill, isAnEnd = true)
