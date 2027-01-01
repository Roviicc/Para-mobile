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
import androidx.compose.ui.geometry.Rect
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
private val DRAWN = 28.dp

/** It is shown 24 across, eyes and all, as the commuter's dot is without its ring. */
private const val SHOWN = 24f / 28

/** Its eyes are the dot's, in a face 24 across set a little up and to the left. */
private val EYES_LEFT = (-4).dp
private val EYES_UP = (-2).dp

private const val MOVING_ALPHA = 0.5f

/**
 * The middle of the map in sight, which the routes near are worked out from once the commuter has
 * moved the map: a ghost that flies out of their dot, and home into it (soul-flight.ts). TalkBack is
 * told by the cards, which say they are from the middle.
 *
 * @param flight the one it is to make, out of the dot or home. Null while it rests in its place.
 * @param isMapMoving it is paler meanwhile.
 * @param sight what of the map is not covered, in pixels.
 * @param at its place, in pixels: the point it marks, or the middle of [sight].
 * @param dotAt where the dot is, in pixels. Null with none, and then nothing flies.
 * @param onLanded the flight is over, or there was none to make.
 */
@Composable
internal fun MiddleGhost(
    flight: SoulFlight?,
    isMapMoving: Boolean,
    sight: () -> Rect?,
    at: () -> Offset?,
    dotAt: () -> Offset?,
    onLanded: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isStill = LocalIsStill.current
    val ms by rememberRunningMs(isRunning = !isStill)
    val shape = remember { PathParser().parsePathString(SHAPE).toPath() }
    val pose = rememberPose(flight, sight, at, dotAt, onLanded)
    val alpha by animateFloatAsState(
        targetValue = if (isMapMoving) MOVING_ALPHA else 1f,
        animationSpec = tween(ParaMotion.BASE_MS, easing = ParaMotion.move),
        label = "ghost",
    )
    Canvas(
        modifier.size(DRAWN).graphicsLayer {
            val place = at()
            val now = pose() ?: SoulPose.Rest
            this.alpha = if (place == null) 0f else 1f
            val middle = (place ?: Offset.Zero) + now.offset
            translationX = middle.x - size.width / 2
            translationY = middle.y - size.height / 2
            scaleX = now.scale * SHOWN
            scaleY = scaleX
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

/** Where it is on its flight, and null in its place. */
@Composable
private fun rememberPose(
    flight: SoulFlight?,
    sight: () -> Rect?,
    at: () -> Offset?,
    dotAt: () -> Offset?,
    onLanded: () -> Unit,
): () -> SoulPose? {
    val isStill = LocalIsStill.current
    val currentOnLanded by rememberUpdatedState(onLanded)
    val currentAt by rememberUpdatedState(at)
    val currentDotAt by rememberUpdatedState(dotAt)

    /** How far off its place the dot is, held on the edge of what is in sight. */
    fun toDot(): Offset? {
        val box = sight() ?: return null
        val dot = currentDotAt() ?: return null
        val place = currentAt() ?: return null
        val x = dot.x.coerceIn(box.left, box.right)
        return Offset(x, dot.y.coerceIn(box.top, box.bottom)) - place
    }
    // In the dot from its first frame, or it would be seen in its place before it flew there.
    var pose by remember {
        val dot = if (isStill) null else toDot()
        mutableStateOf(if (dot == null) null else flight?.poseAt(0f, dot))
    }
    LaunchedEffect(flight) {
        if (flight == null) {
            pose = null
            return@LaunchedEffect
        }
        val from = pose
        var dot = toDot()
        if (!isStill && dot != null) {
            val spec = tween<Float>(SOUL_FLIGHT_MS, easing = LinearEasing)
            animate(0f, 1f, animationSpec = spec) { share, _ ->
                // Read again with each frame, as the map may move it.
                dot = toDot() ?: dot
                dot?.let { pose = flight.poseAt(share, it, from) }
            }
        }
        if (flight == SoulFlight.Out) pose = null
        currentOnLanded()
    }
    return { pose }
}
