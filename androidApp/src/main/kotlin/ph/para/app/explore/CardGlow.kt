package ph.para.app.explore

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.dp

/** The website's glow is half a circle, lit from its flat top and blurred. These are its sizes. */
private val RADIUS = 334.dp
private val MIDDLE_ABOVE_TOP = 37.dp
private val RIGHT_OF_MIDDLE = 20.dp
private const val FLATTENED = 0.72f
private const val STRENGTH = 0.17f

/** A white glow from a card's top, a little right of its middle. */
internal fun Modifier.cardGlow(): Modifier =
    drawBehind {
        val middle = Offset(size.width / 2 + RIGHT_OF_MIDDLE.toPx(), MIDDLE_ABOVE_TOP.toPx())
        val glow =
            Brush.radialGradient(
                0f to Color.White.copy(alpha = STRENGTH),
                HALFWAY to Color.White.copy(alpha = STRENGTH * HALF_LIT),
                1f to Color.Transparent,
                center = middle,
                radius = RADIUS.toPx(),
            )
        scale(scaleX = 1f, scaleY = FLATTENED, pivot = middle) {
            drawCircle(glow, RADIUS.toPx(), middle)
        }
    }

private const val HALFWAY = 0.5f
private const val HALF_LIT = 0.72f
