package ph.para.app.map

import androidx.compose.ui.graphics.Color
import ph.para.shared.model.LngLat

/**
 * A place on an open trip, as the map marks it.
 *
 * @property words what its label says: its name, and for an end which end it is.
 * @property isAnEnd where the trip starts or ends, in that end's colour and not the line's.
 */
internal data class TripMark(
    val at: LngLat,
    val words: String,
    val color: Color,
    val ink: Color,
    val isAnEnd: Boolean,
)
