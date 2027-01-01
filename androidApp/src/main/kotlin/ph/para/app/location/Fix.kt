package ph.para.app.location

import ph.para.shared.model.LngLat
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** How long a good fix is held against a rougher one. */
private val HOLDS_FOR = 10.seconds

/**
 * One reading of where the phone is.
 *
 * @property provider what read it: satellites, cell towers, or the phone joining the two.
 * @property accuracyM the true place is likely within this many metres.
 * @property at when it was read, on the clock that runs since the phone started.
 * @property speedMps in metres a second. Nought when it doesn't say.
 */
internal data class Fix(
    val provider: String,
    val point: LngLat,
    val accuracyM: Float,
    val at: Duration,
    val speedMps: Float = 0f,
) {
    /** Without the point, so that no log or crash report carries it. */
    override fun toString(): String = "Fix(accuracyM=$accuracyM)"
}

/**
 * Whether to move to this fix. Satellites and cell towers report side by side, and a tower's may be
 * a kilometre off, so another provider's rougher fix waits until the better one is old. One
 * provider's own fixes are always followed: each is a little rougher or finer than the last.
 */
internal fun Fix.replaces(last: Fix?): Boolean =
    last == null ||
        provider == last.provider ||
        accuracyM <= last.accuracyM ||
        at - last.at > HOLDS_FOR
