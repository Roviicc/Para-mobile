package ph.para.app.locator

import androidx.compose.ui.geometry.Offset

/**
 * Where the dot lies on the screen. It lies on the ground, and so turns and tilts with the map.
 *
 * @property middle in pixels.
 * @property scale it is smaller from far out.
 * @property degrees how far the map is turned, clockwise.
 * @property flat how much of its height a tilted map leaves it.
 */
internal class DotPlace(
    val middle: Offset,
    val scale: Float,
    val degrees: Float,
    val flat: Float,
)
