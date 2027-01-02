package ph.para.app.walk

import ph.para.shared.domain.StreetWalk
import ph.para.shared.domain.WalkToBoard
import ph.para.shared.domain.haversine
import ph.para.shared.model.LngLat

/**
 * The walk to a route near, as the map draws it.
 *
 * @property ends where it starts and where the route is boarded.
 * @property isStraight no walk along the streets was found, and the straight line is drawn lighter.
 * @property hasLooked the streets were looked at, so this is the walk that stays.
 */
internal class DrawnWalk(
    val ends: WalkToBoard,
    val line: List<LngLat>,
    val metres: Double,
    val isStraight: Boolean,
    val hasLooked: Boolean,
)

/** Plain until the streets were looked at, and lighter only once they gave no walk. */
internal fun walkBeforeLooking(ends: WalkToBoard): DrawnWalk =
    DrawnWalk(
        ends = ends,
        line = listOf(ends.start, ends.end),
        metres = haversine(ends.start, ends.end),
        isStraight = false,
        hasLooked = false,
    )

internal fun walkFound(
    ends: WalkToBoard,
    found: StreetWalk,
): DrawnWalk =
    DrawnWalk(
        ends = ends,
        line = found.line,
        metres = found.metres,
        isStraight = found.straightBecause != null,
        hasLooked = true,
    )
