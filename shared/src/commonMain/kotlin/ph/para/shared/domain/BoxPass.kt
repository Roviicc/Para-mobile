package ph.para.shared.domain

import ph.para.shared.model.LngLat
import kotlin.math.ceil
import kotlin.math.max

/**
 * How near a line must come to a box to pass it, in metres. A hintuan is drawn where people stand
 * and the line follows the road, so the two touch without crossing. Five reaches the box on this
 * side of the road, and not the one across it.
 */
private const val PASS_WITHIN_M = 5.0

/** A line has a vertex every 20 to 30 m, so a box's edges fall between them: it is walked. */
private const val STEP_M = 1.0

/** One stretch of a line past a box: its points, and where along the line it lies. */
internal class BoxPass(
    val points: List<LngLat>,
    val span: Span,
)

/** The ground a line must reach for any of it to pass this box. */
internal fun passBounds(ring: Ring): Bounds = boundsOf(ring).paddedBy(PASS_WITHIN_M + 2 * STEP_M)

/**
 * The pieces of the line that pass this box, in travel order: each stretch inside it, or within
 * five metres of its edge. A road ridden out and back past a box is two passes.
 */
internal fun passesOf(
    track: Track,
    ring: Ring,
): List<BoxPass> {
    if (!isRing(ring) || track.points.size < 2) return emptyList()
    val bounds = passBounds(ring)
    return if (track.bounds.overlaps(bounds)) BoxWalk(track, ring, bounds).walk() else emptyList()
}

/** A step of the walk: on the segment that ends at vertex `vertex`, `part` of the way along it. */
private class Step(
    val point: LngLat,
    val vertex: Int,
    val part: Double,
) {
    val isVertex: Boolean
        get() = part == 1.0
}

/** One walk along a line, noting where it is near a box. */
private class BoxWalk(
    private val track: Track,
    private val ring: Ring,
    private val bounds: Bounds,
) {
    private val passes = mutableListOf<BoxPass>()

    /** The stretch being walked. Empty between stretches. */
    private var current = mutableListOf<Step>()

    /** The last near step between two vertices, so a stretch ends where the box does. */
    private var pending: Step? = null

    /** The step before the stretch, and the one before this. */
    private var beforeCurrent: Step? = null
    private var last: Step? = null

    fun walk(): List<BoxPass> {
        val points = track.points
        take(Step(points.first(), vertex = 0, part = 1.0))
        var vertex = 1
        while (vertex <= points.lastIndex) {
            // Between stretches, a run of the line nowhere near the box is passed over whole.
            val clearTo =
                if (current.isEmpty()) track.endOfRunClearOf(vertex - 1, bounds) else null
            if (clearTo == null) {
                walkSegment(vertex)
            } else {
                last = Step(points[clearTo], clearTo, part = 1.0)
                vertex = clearTo
            }
            vertex++
        }
        close(next = null)
        return passes
    }

    private fun walkSegment(vertex: Int) {
        val a = track.points[vertex - 1]
        val b = track.points[vertex]
        if (boundsOf(listOf(a, b)).overlaps(bounds)) {
            val steps = max(1, ceil(haversine(a, b) / STEP_M).toInt())
            for (step in 1 until steps) {
                val part = step.toDouble() / steps
                take(Step(between(a, b, part), vertex, part))
            }
        }
        take(Step(b, vertex, part = 1.0))
    }

    private fun take(step: Step) {
        val previous = last
        last = step
        val isNear = step.point in bounds && distanceToRingM(step.point, ring) <= PASS_WITHIN_M
        when {
            !isNear -> {
                close(next = step)
            }

            current.isEmpty() -> {
                current += step
                beforeCurrent = previous
                pending = null
            }

            step.isVertex -> {
                current += step
                pending = null
            }

            else -> {
                pending = step
            }
        }
    }

    private fun close(next: Step?) {
        val first = current.firstOrNull() ?: return
        pending?.let(current::add)
        // One point alone is drawn from the step before it, or to the one after: a metre's stub, so
        // that a line which only comes near at its end still has a stretch to end a ride at.
        val steps =
            when {
                current.size > 1 -> current
                else -> beforeCurrent?.let { listOf(it, first) } ?: listOf(first, next ?: first)
            }
        passes +=
            BoxPass(steps.map { it.point }, Span(metresOf(steps.first()), metresOf(steps.last())))
        current = mutableListOf()
        pending = null
    }

    private fun metresOf(step: Step): Double {
        if (step.vertex == 0) return 0.0
        val before = track.metresAt[step.vertex - 1]
        return before + (track.metresAt[step.vertex] - before) * step.part
    }
}
