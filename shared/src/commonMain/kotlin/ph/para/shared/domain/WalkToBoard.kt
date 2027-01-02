package ph.para.shared.domain

import ph.para.shared.model.Direction
import ph.para.shared.model.LngLat
import ph.para.shared.model.PublishedMap

/**
 * The walk to where a route opened from the routes near is boarded.
 *
 * @property start where the routes were measured from, which may be the commuter.
 * @property end a road route's kerb, or a train's, the ferry's or the busway's place on its line.
 * @property place the place it is boarded at, by the name people say. Null on the road.
 */
public data class WalkToBoard(
    val start: LngLat,
    val end: LngLat,
    val place: String?,
) {
    /** Without where it starts and ends, so that no log carries it. */
    override fun toString(): String = "WalkToBoard"
}

/**
 * The walk from `start` to where `direction` is boarded, as the website has it (use-from-you.ts).
 *
 * @param opened the way the commuter opened from the routes near. The same route's other way, which
 *   Vice Versa turns to, is boarded at its own nearest place, across the road.
 * @return null where the other way is boarded nowhere.
 */
public fun walkToBoard(
    start: LngLat,
    direction: Direction,
    opened: NearWay,
    map: PublishedMap,
): WalkToBoard? {
    val isOpened = direction.id == opened.direction.id
    val places = if (isOpened) listOf(opened.board.id) else placesBoarding(direction, map)
    val boarding = boardingFrom(start, direction, map.hotspots, places)
    return when {
        boarding != null -> {
            WalkToBoard(start, boarding.onTheKerb(direction), boarding.place?.let(::hotspotLabel))
        }

        // With no line to split it is still boarded where the list said.
        isOpened -> {
            WalkToBoard(start, opened.board.point, hotspotLabel(opened.board))
        }

        else -> {
            null
        }
    }
}

/** On the right of travel, so that the other way is boarded across the road. */
internal fun Boarding.onTheKerb(direction: Direction): LngLat =
    if (isLineMode(direction.route.mode)) at else kerbOf(at, ahead, behind)
