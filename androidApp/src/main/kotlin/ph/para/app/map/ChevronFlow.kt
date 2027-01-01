package ph.para.app.map

import kotlin.math.min

/** Fifteen times a second still reads as a flow, and leaves a cheap phone its time. */
internal const val FLOW_STEP_MS = 1000.0 / 15

/** How long they flow once a route lights up, and again each time a finger moves the map. */
private const val FLOWS_FOR_MS = 3000.0

/** Steps this late, one after another for this long, are a phone that can't keep up. */
private const val SLOW_STEP_MS = 4 * FLOW_STEP_MS
private const val SLOW_FOR_MS = 2000.0

/** A step this late is a phone that was put away, and not a slow one. */
private const val AWAY_MS = 2000.0

/** The first steps after a change say little: the map is still reading its tiles. */
private const val WARM_FOR_MS = 1500.0

/** What the chevrons do after a step: flow on, or rest, with their time up or the phone too slow. */
internal enum class Flowed { On, ForItsWhile, TooSlowly }

/** How far the chevrons have flowed, and when they rest (direction-arrows.ts). */
internal class ChevronFlow {
    var flowedMs = 0.0
        private set

    private var startedAt = 0.0
    private var sinceStart = 0.0
    private var lateMs = 0.0

    /** They flow on from where they rest. */
    fun start() {
        startedAt = flowedMs
        sinceStart = 0.0
        lateMs = 0.0
    }

    /**
     * Moves them on by the time since the last step, or by two steps at most: a step that came late
     * is no leap.
     */
    fun step(gapMs: Double): Flowed {
        sinceStart = if (gapMs > AWAY_MS) 0.0 else sinceStart + gapMs
        lateMs = if (sinceStart > WARM_FOR_MS && gapMs > SLOW_STEP_MS) lateMs + gapMs else 0.0
        if (lateMs >= SLOW_FOR_MS) return Flowed.TooSlowly
        flowedMs += min(gapMs, 2 * FLOW_STEP_MS)
        return if (flowedMs - startedAt < FLOWS_FOR_MS) Flowed.On else Flowed.ForItsWhile
    }
}
