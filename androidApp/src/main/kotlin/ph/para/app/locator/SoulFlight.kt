package ph.para.app.locator

import androidx.compose.ui.geometry.Offset
import kotlin.math.max
import kotlin.math.pow

/**
 * How long the ghost of the middle in sight takes between there and the commuter's dot
 * (soul-flight.ts). The website's own time, and not a token.
 */
internal const val SOUL_FLIGHT_MS = 650

private const val POP_OUT_SHARE = 0.3f
private const val FLY_HOME_SHARE = 0.7f
private const val SWELLS_BY = 0.2f
private const val SWELLS_UNTIL = 0.4f

/** A flight that turns back leaves where it had got to over this share of the new one. */
private const val CATCH_UP_SHARE = 0.3f
private const val BACK = 1.70158f

/** Out of the dot as the routes near leave it, and home into it as they come back. */
internal enum class SoulFlight { Out, Home }

/** Where the ghost is, from its place at the middle, and its size. */
internal class SoulPose(
    val offset: Offset,
    val scale: Float,
) {
    companion object {
        val Rest = SoulPose(Offset.Zero, scale = 1f)
    }
}

/**
 * The ghost [share] of the way through a flight.
 *
 * @param dot where the dot is, from the ghost's place.
 * @param from where a flight this one cut short had got to.
 */
internal fun SoulFlight.poseAt(
    share: Float,
    dot: Offset,
    from: SoulPose? = null,
): SoulPose {
    val own = if (this == SoulFlight.Out) outAt(share, dot) else homeAt(share, dot)
    val caught = (share / CATCH_UP_SHARE).coerceAtMost(1f)
    if (from == null || caught == 1f) return own
    return SoulPose(
        offset = from.offset + (own.offset - from.offset) * caught,
        scale = from.scale + (own.scale - from.scale) * caught,
    )
}

/** It pops out of the dot, and then flies to its place. */
private fun outAt(
    share: Float,
    dot: Offset,
): SoulPose {
    if (share < POP_OUT_SHARE) return SoulPose(dot, max(0f, popped(share / POP_OUT_SHARE)))
    val flown = easeInOut((share - POP_OUT_SHARE) / (1 - POP_OUT_SHARE))
    return SoulPose(dot * (1 - flown), scale = 1f)
}

/** It flies to the dot, swells a little, and shrinks away into it. */
private fun homeAt(
    share: Float,
    dot: Offset,
): SoulPose {
    if (share < FLY_HOME_SHARE) return SoulPose(dot * easeInOut(share / FLY_HOME_SHARE), scale = 1f)
    val popped = ((share - FLY_HOME_SHARE) / (1 - FLY_HOME_SHARE)).coerceAtMost(1f)
    val scale =
        if (popped < SWELLS_UNTIL) {
            1 + SWELLS_BY * popped / SWELLS_UNTIL
        } else {
            (1 + SWELLS_BY) * (1 - (popped - SWELLS_UNTIL) / (1 - SWELLS_UNTIL))
        }
    return SoulPose(dot, max(0f, scale))
}

private fun easeInOut(u: Float): Float =
    if (u < 1f / 2) CUBE_IN * u.pow(CUBE) else 1 - (2 - 2 * u).pow(CUBE) / 2

private const val CUBE = 3
private const val CUBE_IN = 4

/** A little past its size, and back. */
private fun popped(u: Float): Float = 1 + (BACK + 1) * (u - 1).pow(CUBE) + BACK * (u - 1).pow(2)
