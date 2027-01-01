package ph.para.shared.domain

import ph.para.shared.model.Bound
import ph.para.shared.model.Direction
import ph.para.shared.model.Hotspot
import ph.para.shared.model.Livery
import ph.para.shared.model.PublishedMap
import ph.para.shared.model.TransportMode
import ph.para.shared.model.Vehicle

/** What a whole trip costs. */
public sealed interface TripFare {
    /** The ferry. */
    public data object Free : TripFare

    public data class Pesos(
        val fare: Fare,
    ) : TripFare
}

/** What is to be known before riding a line, said at the foot of its trips. */
public enum class LineNote { FerryHours, }

/**
 * What a trip's card shows.
 *
 * @property from where it leaves, or a loop's own name for [loopName]'s trip.
 * @property distance its length, `9.3km`.
 * @property estimate its time. Null for a ride the design draws no vehicle for.
 * @property otherWay the route's other direction, when that is drawn.
 * @property otherBound the bound of the other way, when it has one.
 * @property hasOtherWay whether the route runs two ways at all. A loop does not.
 * @property others the routes that leave from the same place.
 */
public data class TripCard(
    val livery: Livery,
    val vehicle: Vehicle?,
    val from: String,
    val to: String,
    val via: String?,
    val loopName: String?,
    val fromCode: String?,
    val toCode: String?,
    val distance: String,
    val fare: TripFare?,
    val estimate: TravelEstimate?,
    val bound: Bound?,
    val otherWay: Direction?,
    val otherBound: Bound?,
    val hasOtherWay: Boolean,
    val others: List<CardRow>,
    val timeline: Timeline,
    val note: LineNote?,
)

/** @param date the day it is in Manila, for the fares of that day. */
public fun tripCard(
    trip: Trip,
    map: PublishedMap,
    fares: Fares,
    date: String,
): TripCard {
    val direction = trip.direction
    val isLoop = direction.route.isLoop
    val timeline = trip.timeline
    val ends = directionEnds(direction)
    val from = timeline.from?.label?.takeIf { isLoop } ?: ends.from
    val to = (timeline.to ?: timeline.from)?.label?.takeIf { isLoop } ?: ends.to
    val vehicle = vehicleOf(direction)
    val other = otherDirection(map.directions, direction).takeUnless { isLoop }
    return TripCard(
        livery = liveryOf(direction),
        vehicle = vehicle,
        from = from,
        to = to,
        via = directionRowParts(direction).via,
        loopName = (direction.name ?: from).takeIf { isLoop },
        fromCode = railLineOf(direction)?.let { stationCode(it, from) },
        toCode = railLineOf(direction)?.let { stationCode(it, to) },
        distance = kilometres(trip.metres),
        fare = fareOf(trip, fares, date),
        estimate = vehicle?.let { estimateTravel(it, trip.metres, timeline.between.size) },
        bound = railBound(direction),
        otherWay = other?.takeIf(::isDrawn),
        otherBound = railBound(direction)?.opposite(),
        hasOtherWay = other != null,
        others = otherRoutesFrom(map.directions, direction, map.hotspots).map(::cardRow),
        timeline = timeline,
        note = LineNote.FerryHours.takeIf { direction.route.routeCode == FERRY_LINE },
    )
}

private fun cardRow(direction: Direction): CardRow =
    directionRowParts(direction).let { CardRow(direction, to = it.to, via = it.via) }

private fun fareOf(
    trip: Trip,
    fares: Fares,
    date: String,
): TripFare? {
    if (trip.direction.route.mode == TransportMode.Ferry) return TripFare.Free
    val from = trip.timeline.from?.label
    val to = trip.timeline.to?.label
    return fares.ofRide(trip.direction, trip.metres, from, to, date)?.let(TripFare::Pesos)
}

private fun Bound.opposite(): Bound =
    when (this) {
        Bound.Northbound -> Bound.Southbound
        Bound.Southbound -> Bound.Northbound
        Bound.Eastbound -> Bound.Westbound
        Bound.Westbound -> Bound.Eastbound
    }

/**
 * The drawn routes that leave from the place a direction leaves from, one direction of each, in the
 * map's order. Two boxes of one place are one place.
 */
internal fun otherRoutesFrom(
    all: List<Direction>,
    of: Direction,
    hotspots: List<Hotspot>,
): List<Direction> {
    val places = hotspots.associate { it.id to placeKey(it) }
    val startOf = { direction: Direction ->
        directionEndHotspots(direction).from?.let { places[it] ?: "box:$it" }
    }
    val start = startOf(of) ?: return emptyList()
    return all
        .filter { it.routeId != of.routeId && isDrawn(it) && startOf(it) == start }
        .distinctBy { it.routeId }
}
