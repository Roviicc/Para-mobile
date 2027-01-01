package ph.para.app.locator

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp
import ph.para.app.design.LocalIsStill
import ph.para.app.design.ParaColors
import ph.para.app.design.ParaMotion

/** The website's drawing (middle-ghost.tsx), 28 across. */
private const val SHAPE =
    "M3.75 10.75A10.25 10.25 0 0 1 24.25 10.75V12.8A2.25 2.25 0 0 1 24.25 17.3L24.6 26.4" +
        "Q21.98 29 19.35 26.4Q16.73 29 14.1 26.4Q11.48 29 8.85 26.4Q6.23 29 3.6 26.4" +
        "L3.75 17.3A2.25 2.25 0 0 1 3.75 12.8Z"
private val ACROSS = 28.dp

/** Its eyes are the dot's, in a face 24 across set a little up and to the left. */
private val EYES_LEFT = (-4).dp
private val EYES_UP = (-2).dp

private const val MOVING_ALPHA = 0.5f

/**
 * The middle of the map in sight, which the routes near are worked out from once the commuter has
 * moved the map: a ghost that flies out of their dot, and home into it (soul-flight.ts). TalkBack is
 * told by the cards, which say they are from the middle.
 *
 * @param isAway the routes near are worked out from the middle. It flies out as that turns true,
 *   and home as it turns false.
 * @param isMapMoving it is paler meanwhile.
 * @param middle where its place is, in pixels.
 * @param dotAt where the dot is, in pixels. Null with none, and then nothing flies.
 * @param onHome it is in the dot again.
 */
@Composable
internal fun MiddleGhost(
    isAway: Boolean,
    isMapMoving: Boolean,
    middle: () -> Offset?,
    dotAt: () -> Offset?,
    onHome: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isStill = LocalIsStill.current
    val ms by rememberRunningMs(isRunning = !isStill)
    val shape = remember { PathParser().parsePathString(SHAPE).toPath() }
    val currentOnHome by rememberUpdatedState(onHome)
    var pose by remember { mutableStateOf<SoulPose?>(null) }
    LaunchedEffect(isAway) {
        val flight = if (isAway) SoulFlight.Out else SoulFlight.Home
        val from = pose
        if (!isStill && dotAt() != null) {
            var dot = Offset.Zero
            val spec = tween<Float>(SOUL_FLIGHT_MS, easing = LinearEasing)
            animate(0f, 1f, animationSpec = spec) { share, _ ->
                val (at, place) = dotAt() to middle()
                if (at != null && place != null) dot = at - place
                pose = flight.poseAt(share, dot, from)
            }
        }
        pose = null
        if (!isAway) currentOnHome()
    }
    val alpha by animateFloatAsState(
        targetValue = if (isMapMoving) MOVING_ALPHA else 1f,
        animationSpec = tween(ParaMotion.BASE_MS, easing = ParaMotion.move),
        label = "ghost",
    )
    Canvas(
        modifier.size(ACROSS).graphicsLayer {
            val place = middle()
            val now = pose ?: SoulPose.Rest
            this.alpha = if (place == null) 0f else 1f
            val at = (place ?: Offset.Zero) + now.offset
            translationX = at.x - size.width / 2
            translationY = at.y - size.height / 2
            scaleX = now.scale
            scaleY = now.scale
            clip = false
        },
    ) {
        scale(density, Offset.Zero) {
            drawPath(shape, ParaColors.cardRedSurface, alpha = alpha)
        }
        translate(EYES_LEFT.toPx(), EYES_UP.toPx()) {
            drawEyes(
                if (isStill) DotFace.Glance.stillEyes(false) else DotFace.Glance.eyesAt(ms, false),
            )
        }
    }
}
