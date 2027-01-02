package ph.para.shared.domain

import ph.para.shared.model.Hotspot
import ph.para.shared.model.LngLat

/**
 * How far along the way ahead the map takes in, with the walk: little enough to stay close to the
 * commuter.
 */
private const val AHEAD_FRAMED_M = 600.0

/**
 * What the map takes in as a route is opened from the routes near: the walk from where they were
 * measured to where it is boarded, and the first of the way ahead. Not the whole route.
 */
public fun walkAndAhead(
    start: LngLat,
    way: NearWay,
    hotspots: List<Hotspot>,
): List<LngLat> {
    val boarding =
        boardingFrom(start, way.direction, hotspots, listOf(way.board.id))
            ?: return listOf(start, way.board.point)
    val ahead = Track(boarding.ahead)
    val end = boarding.onTheKerb(way.direction)
    return listOf(start, end) + ahead.slice(0.0, minOf(AHEAD_FRAMED_M, ahead.lengthM))
}
