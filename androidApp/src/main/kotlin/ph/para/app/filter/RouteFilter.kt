package ph.para.app.filter

import ph.para.shared.domain.ModePick
import ph.para.shared.domain.isDrawn
import ph.para.shared.domain.passesModePicks
import ph.para.shared.model.Direction

/** How many routes are left under these picks: one for both ways round. */
internal fun routesLeft(
    directions: List<Direction>,
    picks: Set<ModePick>,
): Int =
    directions
        .filter { isDrawn(it) && passesModePicks(it, picks) }
        .distinctBy { it.routeId }
        .size

/** The picks with one turned over. */
internal fun Set<ModePick>.toggled(pick: ModePick): Set<ModePick> =
    if (pick in this) this - pick else this + pick
