package ph.para.app.locator

import ph.para.shared.model.CommuterWhere
import ph.para.shared.model.LngLat

/**
 * The commuter, as their dot knows them. Not a data class, so that no log carries where they are.
 *
 * @property speedMps how fast they go, in metres a second. Nought when the phone doesn't say.
 * @property asks how often they asked where they are, which the dot takes as a tap on it.
 */
internal class Commuter(
    val where: CommuterWhere,
    val speedMps: Float = 0f,
    val asks: Int = 0,
)

/**
 * What is open, for the dot to look at as it is picked.
 *
 * @property key another for each thing that can be picked. Null while nothing is open.
 * @property lines where it is: a route's line, or the one point of a place.
 */
internal class Pick(
    val key: String?,
    val lines: List<List<LngLat>>,
)
