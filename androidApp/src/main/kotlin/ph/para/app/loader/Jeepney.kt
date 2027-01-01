package ph.para.app.loader

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import ph.para.app.R
import ph.para.app.design.LocalIsStill

private val WIDE = 160.dp
private val TALL = 80.dp

/** The middles of its wheels, which they turn about. */
private val BACK_WHEEL = DpOffset(38.dp, 57.75.dp)
private val FRONT_WHEEL = DpOffset(125.75.dp, 57.75.dp)

/** The website's jeepney, driving in its place. It stands while the phone asks for no animations. */
@Composable
internal fun Jeepney(modifier: Modifier = Modifier) {
    val road = painterResource(R.drawable.loader_road)
    val dashes = painterResource(R.drawable.loader_dashes)
    val cuts =
        listOf(
            painterResource(R.drawable.loader_body_1),
            painterResource(R.drawable.loader_body_2),
            painterResource(R.drawable.loader_body_3),
        )
    val backWheel = painterResource(R.drawable.loader_wheel_back)
    val frontWheel = painterResource(R.drawable.loader_wheel_front)
    val pose = drive()
    // Read only as it is drawn, so that nothing is laid out again on the way.
    Canvas(modifier.size(WIDE, TALL).clipToBounds()) {
        val now = pose()
        paint(road)
        translate(left = now.dashesDp.dp.toPx()) { paint(dashes) }
        translate(top = now.bobDp.dp.toPx()) { paint(cuts[now.cut]) }
        turned(backWheel, now.wheelDegrees, BACK_WHEEL)
        turned(frontWheel, now.wheelDegrees, FRONT_WHEEL)
    }
}

@Composable
private fun drive(): () -> LoaderPose {
    if (LocalIsStill.current) return { LoaderPose.Still }
    val ms by rememberInfiniteTransition("drive").animateFloat(
        initialValue = 0f,
        targetValue = LOADER_ROUND_MS.toFloat(),
        animationSpec = infiniteRepeatable(tween(LOADER_ROUND_MS, easing = LinearEasing)),
        label = "ms",
    )
    return { LoaderPose.at(ms) }
}

private fun DrawScope.paint(part: Painter) = with(part) { draw(size) }

private fun DrawScope.turned(
    wheel: Painter,
    degrees: Float,
    middle: DpOffset,
) = rotate(degrees, Offset(middle.x.toPx(), middle.y.toPx())) { paint(wheel) }
