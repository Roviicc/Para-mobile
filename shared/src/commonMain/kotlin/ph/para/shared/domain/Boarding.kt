package ph.para.shared.domain

import ph.para.shared.model.Direction
import ph.para.shared.model.Hotspot
import ph.para.shared.model.LngLat
import ph.para.shared.model.PublishedMap

/**
 * Where a commuter boards a direction, and its line split there, in the order the jeep goes.
 *
 * @property place the place to board at. Null where it is flagged down on the road.
 * @property at the point of its line where it is boarded.
 * @property ahead the line from there to where it goes. On a loop, the whole way round.
 * @property behind the line from where it leaves to there. Nothing on a loop.
 */
public data class Boarding(
    val place: Hotspot?,
    val at: LngLat,
    val ahead: List<LngLat>,
    val behind: List<LngLat>,
)

/**
 * How little may be left ahead of a point for a ride to be flagged down there: about a hotspot's
 * box. Nearer its end, a commuter would board where the direction goes, which no one does.
 */
private const val LINE_END_M = 60

/**
 * Where a commuter coming from `start` boards a direction. One that stops anywhere is boarded at
 * the point of its line nearest them, unless that is at the line's end. Any other, or that one
 * then, at the nearest of `places`. Null with no line, or nowhere to board.
 *
 * Never at a box of the place the direction goes to, even when `places` holds one.
 */
public fun boardingFrom(
    start: LngLat,
    direction: Direction,
    hotspots: List<Hotspot>,
    places: List<String>,
): Boarding? = boardingFrom(start, RiddenLine(direction, hotspots), places)

internal fun boardingFrom(
    start: LngLat,
    ridden: RiddenLine,
    places: List<String>,
): Boarding? =
    if (ridden.track.points.size < 2) {
        null
    } else {
        onTheRoad(start, ridden) ?: atAPlace(start, ridden, places)
    }

/** Flagged down at the point nearest the commuter. Null for one that is not, or is ending there. */
private fun onTheRoad(
    start: LngLat,
    ridden: RiddenLine,
): Boarding? {
    if (!stopsAnywhere(ridden.direction)) return null
    val boarding = splitAt(ridden, ridden.track.metresNearest(start), place = null)
    val isEndingThere = Track(boarding.ahead).lengthM < LINE_END_M
    return boarding.takeIf { ridden.direction.route.isLoop || !isEndingThere }
}

/** At the place's dot, or at the point of the line nearest it when the line passes none of it. */
private fun atAPlace(
    start: LngLat,
    ridden: RiddenLine,
    places: List<String>,
): Boarding? {
    val boxes = places.mapNotNull(ridden::hotspot).filterNot(ridden::goesTo)
    return nearestPlace(start, boxes)?.let { box ->
        val metres = ridden.metresTo(box.id) ?: ridden.track.metresNearest(box.point)
        splitAt(ridden, metres, box)
    }
}

/** Whether a box is one of the place the direction goes to, and not the one it leaves from. */
private fun RiddenLine.goesTo(box: Hotspot): Boolean =
    !direction.route.isLoop &&
        toHotspot != null &&
        placeKey(box) == placeKey(toHotspot) &&
        box.id != fromHotspot?.id

internal fun nearestPlace(
    at: LngLat,
    places: List<Hotspot>,
): Hotspot? = places.minByOrNull { haversine(at, it.point) }

private fun splitAt(
    ridden: RiddenLine,
    metres: Double,
    place: Hotspot?,
): Boarding {
    val track = ridden.track
    if (ridden.direction.route.isLoop) {
        val round = loopFrom(track.points, metres)
        return Boarding(place, at = round.first(), ahead = round, behind = emptyList())
    }
    return Boarding(
        place = place,
        at = track.pointAt(metres).point,
        ahead = track.slice(metres, track.lengthM),
        behind = track.slice(0.0, metres),
    )
}

/**
 * The places a direction is boarded at when a trip turns to it (Vice Versa): those it is linked to
 * and its own start, never the box it goes to.
 */
public fun placesBoarding(
    direction: Direction,
    map: PublishedMap,
): List<String> {
    val linked = linkedHotspots(direction, map.hotspots, map.links).map { it.id }
    val ends = directionEndHotspots(direction)
    return (linked + listOfNotNull(ends.from)).distinct().filter { it != ends.to }
}
