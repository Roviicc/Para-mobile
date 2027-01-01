package ph.para.app.map

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * How much of the map is covered from each side. What the app brings into sight goes to the middle
 * of the rest.
 */
internal data class MapRoom(
    val left: Dp = 0.dp,
    val top: Dp = 0.dp,
    val bottom: Dp = 0.dp,
) {
    /** In pixels from the left, top, right and bottom, as the map takes it. */
    fun toPixels(density: Density): DoubleArray =
        with(density) {
            doubleArrayOf(
                left.toPx().toDouble(),
                top.toPx().toDouble(),
                0.0,
                bottom.toPx().toDouble(),
            )
        }
}
