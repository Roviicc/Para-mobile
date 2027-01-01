package ph.para.app.map

import ph.para.shared.model.CommuterWhere
import ph.para.shared.model.Direction
import ph.para.shared.model.Hotspot
import ph.para.shared.model.MapLandmark

/**
 * What the map draws over the streets.
 *
 * @property resting the routes drawn pale.
 * @property lit the routes drawn over them, each in its own colours.
 * @property commuter where their dot is, and how sure the phone is. Null draws none.
 */
internal data class MapContents(
    val resting: List<Direction> = emptyList(),
    val lit: List<LitRoute> = emptyList(),
    val hotspots: List<Hotspot> = emptyList(),
    val landmarks: List<MapLandmark> = emptyList(),
    val commuter: CommuterWhere? = null,
)
