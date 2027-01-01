package ph.para.app.design

import androidx.compose.foundation.background
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.draw.innerShadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp

/** One layer of a shadow, as CSS's `box-shadow` writes it: lengths in dp, a colour with its share. */
internal data class ShadowLayer(
    val isInset: Boolean,
    val x: Float,
    val y: Float,
    val blur: Float,
    val spread: Float,
    val color: Color,
)

internal fun drop(
    x: Float,
    y: Float,
    blur: Float,
    spread: Float,
    color: Color,
): ShadowLayer = ShadowLayer(isInset = false, x, y, blur, spread, color)

internal fun inset(
    x: Float,
    y: Float,
    blur: Float,
    spread: Float,
    color: Color,
): ShadowLayer = ShadowLayer(isInset = true, x, y, blur, spread, color)

/**
 * A filled shape with its shadows: those it casts under the fill, those sunk into it over the fill,
 * and what it holds over them all.
 */
internal fun Modifier.surface(
    shape: Shape,
    color: Color,
    shadows: List<ShadowLayer> = emptyList(),
): Modifier = surface(shape, SolidColor(color), shadows)

/** As the other, for a shape filled with a gradient. */
internal fun Modifier.surface(
    shape: Shape,
    fill: Brush,
    shadows: List<ShadowLayer> = emptyList(),
): Modifier {
    // CSS draws the first layer on top, and a modifier draws over the one before it.
    val (sunk, cast) = shadows.asReversed().partition { it.isInset }
    val lifted = cast.fold(this) { onto, layer -> onto.dropShadow(shape, layer.toShadow()) }
    return sunk
        .fold(lifted.background(fill, shape)) { onto, layer ->
            onto.innerShadow(shape, layer.toShadow())
        }.clip(shape)
}

/** CSS blurs a shadow by half its length, and Android by about 0.58 of the radius it is given. */
internal const val CSS_BLUR_TO_RADIUS = 0.87f

private fun ShadowLayer.toShadow() =
    Shadow(
        radius = (blur * CSS_BLUR_TO_RADIUS).dp,
        color = color,
        spread = spread.dp,
        offset = DpOffset(x.dp, y.dp),
    )
