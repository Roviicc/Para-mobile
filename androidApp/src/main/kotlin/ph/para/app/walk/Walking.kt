package ph.para.app.walk

import ph.para.shared.domain.WalkToBoard
import ph.para.shared.model.WalkWay

/**
 * The walk to a route opened from the routes near.
 *
 * @property walk null draws none.
 * @property isOnItsWay the app is about to take the map to it.
 * @property onStreets the streets the map has loaded, for the walk with these ends to be looked for
 *   along.
 */
internal class Walking(
    val walk: DrawnWalk?,
    val isOnItsWay: Boolean,
    val onStreets: (WalkToBoard, () -> List<WalkWay>) -> Unit,
)
