package ph.para.app.location

import ph.para.shared.model.LngLat
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** How long a good fix is held against a rougher one. */
private val HOLDS_FOR = 10.seconds

/**
 * One reading of where the phone is.
 *
 * @property accuracyM the true place is likely within this many metres.
 * @property at when it was read, on the clock that runs since the phone started.
 */
internal data class Fix(
    val point: LngLat,
    val accuracyM: Float,
    val at: Duration,
) {
    /** Without the point, so that no log or crash report carries it. */
    override fun toString(): String = "Fix(accuracyM=$accuracyM)"
}

/**
 * Whether to move to this fix. Satellites and cell towers report side by side, and a tower's may be
 * a kilometre off, so a rougher fix waits until the better one is old.
 */
internal fun Fix.replaces(last: Fix?): Boolean =
    last == null || accuracyM <= last.accuracyM || at - last.at > HOLDS_FOR
