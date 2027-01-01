package ph.para.app.map

import ph.para.app.locator.Commuter
import ph.para.app.locator.Pick
import ph.para.shared.model.Direction
import ph.para.shared.model.Hotspot
import ph.para.shared.model.LngLat
import ph.para.shared.model.MapLandmark

/**
 * What the map draws over the streets.
 *
 * @property resting the routes drawn pale.
 * @property lit the routes drawn over them, each in its own colours.
 * @property marks the places of the open trip.
 * @property markedTrip another for each trip that is marked. Null while none is.
 * @property frame what to bring into sight whole, each time [framed] changes.
 * @property isFrameWhole it is in sight whole, and the map was not taken elsewhere since.
 * @property isFrameFlownTo goes there as to a place that may be far, and not as to a route in sight.
 * @property commuter where their dot is, and how sure the phone is. Null draws none.
 * @property pick what is open, which their dot looks at.
 * @property isFromMiddle the routes near are worked out from the middle in sight, and not from them.
 * @property isCardOpen a route, a place or a list is open over the map.
 */
internal data class MapContents(
    val resting: List<Direction> = emptyList(),
    val lit: List<LitRoute> = emptyList(),
    val hotspots: List<Hotspot> = emptyList(),
    val landmarks: List<MapLandmark> = emptyList(),
    val marks: List<TripMark> = emptyList(),
    val markedTrip: String? = null,
    val frame: List<LngLat> = emptyList(),
    val framed: Int = 0,
    val isFrameWhole: Boolean = false,
    val isFrameFlownTo: Boolean = false,
    val commuter: Commuter? = null,
    val pick: Pick = Pick(key = null, lines = emptyList()),
    val isFromMiddle: Boolean = false,
    val isCardOpen: Boolean = false,
)
