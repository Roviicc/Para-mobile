package ph.para.app.locator

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.MotionDurationScale
import kotlinx.coroutines.withContext
import ph.para.app.design.LocalIsStill
import ph.para.app.map.FOLLOW_MS
import ph.para.shared.domain.haversine
import ph.para.shared.model.LngLat

/**
 * Farther than this from where the dot stands, a new fix is a jump, as on the website: after a long
 * gap or a bad fix, a glide would show a way nobody went.
 */
private const val GLIDE_AT_MOST_M = 200

/**
 * How MapLibre Android eases its camera. The website's differs, and the dot there goes by that one:
 * what counts is that the dot and the camera that follows it move as one.
 */
private val CameraEasing = CubicBezierEasing(0f, 0f, 0.25f, 1f)

/** The map's camera takes its time whatever speed the phone gives its animations, and so does the dot. */
private object CameraSpeed : MotionDurationScale {
    override val scaleFactor = 1f
}

/** Where the commuter's dot is drawn: on its way from one fix to the next. */
@Stable
internal class GlidingDot(
    first: LngLat?,
) {
    /** Null while nobody knows where they are. */
    var at: LngLat? by mutableStateOf(first)
        private set

    /** Glides there from wherever it is, also in the middle of another glide. */
    suspend fun goTo(
        fix: LngLat?,
        isStill: Boolean,
    ) {
        val from = at
        if (from == null || fix == null) {
            at = fix
            return
        }
        if (isStill || haversine(from, fix) > GLIDE_AT_MOST_M) {
            at = fix
            return
        }
        withContext(CameraSpeed) {
            animate(0f, 1f, animationSpec = tween(FOLLOW_MS, easing = CameraEasing)) { share, _ ->
                at = if (share == 1f) fix else from.towards(fix, share)
            }
        }
    }
}

private fun LngLat.towards(
    other: LngLat,
    share: Float,
) = LngLat(lng = lng + (other.lng - lng) * share, lat = lat + (other.lat - lat) * share)

@Composable
internal fun rememberGlidingDot(fix: LngLat?): GlidingDot {
    val dot = remember { GlidingDot(fix) }
    val isStill = LocalIsStill.current
    LaunchedEffect(dot, fix, isStill) { dot.goTo(fix, isStill) }
    return dot
}
