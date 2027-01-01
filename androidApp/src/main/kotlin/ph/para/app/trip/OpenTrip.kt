package ph.para.app.trip

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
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
 * @property stops the places between its ends, where the map marks them.
 */
internal class OpenTrip(
    val direction: Direction,
    val card: TripCard,
    val line: List<LngLat>,
    val stops: List<RowStop>,
)

/**
 * The trip a direction makes, or null until it is worked out. Once its full line is read it is
 * worked out again, and the one before stays until then.
 *
 * @param where the commuter, for where a loop's trip starts. It is asked for as the trip opens.
 */
@Composable
internal fun rememberTrip(
    direction: Direction?,
    map: PublishedMap?,
    where: CommuterWhere?,
): OpenTrip? {
    val trip by produceState<OpenTrip?>(null, direction, map) {
        if (direction == null || map == null) {
            value = null
            return@produceState
        }
        value = withContext(Dispatchers.Default) { openTrip(direction, map, where) }
    }
    return trip?.takeIf { it.direction.id == direction?.id }
}

private fun openTrip(
    direction: Direction,
    map: PublishedMap,
    where: CommuterWhere?,
): OpenTrip {
    val tip =
        if (direction.route.isLoop) {
            loopTip(
                direction,
                map,
                where,
                openedFrom = null,
            )
        } else {
            null
        }
    val trip = Trip(direction, map, tip)
    return OpenTrip(
        direction = direction,
        card = tripCard(trip, map, Fares(), manilaDate(Clock.System.now())),
        line = lineAsRidden(direction, map.hotspots),
        stops = trip.rowStops,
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
    // A loop comes back to where it starts, so it has one end to mark.
    if (trip.card.loopName != null) return stops
    return stops +
        endMark(trip.line.first(), start, ParaColors.tripStart) +
        endMark(trip.line.last(), end, ParaColors.tripEnd)
}

private fun endMark(
    at: LngLat,
    words: String,
    color: Color,
) = TripMark(at, words, color, ink = ParaColors.textOnFill, isAnEnd = true)
