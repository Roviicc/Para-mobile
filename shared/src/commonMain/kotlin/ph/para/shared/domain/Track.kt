package ph.para.shared.domain

import ph.para.shared.model.LngLat
import kotlin.math.max

/** A stretch of a line, in metres along it. */
internal data class Span(
    val fromM: Double,
    val toM: Double,
) {
    val middleM: Double
        get() = (fromM + toM) / 2
}

/**
 * A line's points in the order they are ridden, measured along themselves. Places on it are
 * compared by metres, never by where the road happens to run, so a road out and back is read the
 * way it is driven.
 */
internal class Track(
    val points: List<LngLat>,
) {
    /** Metres along the line at each of its points. */
    val metresAt: List<Double> by lazy {
        points.zipWithNext(::haversine).runningFold(0.0, Double::plus)
    }

    val lengthM: Double
        get() = metresAt.last()

    val bounds: Bounds by lazy { boundsOf(points) }

    /** The box around each run of [RUN_SEGMENTS] segments, so a walk passes over those far off. */
    private val runs: List<Bounds> by lazy {
        (0 until points.lastIndex step RUN_SEGMENTS).map { first ->
            boundsOf(points.subList(first, runEnd(first) + 1))
        }
    }

    private fun runEnd(first: Int): Int = minOf(first + RUN_SEGMENTS, points.lastIndex)

    /**
     * The last point of the run that starts at point `first`, when nothing of it reaches `box`.
     * Null when it may, and when no run starts there.
     */
    fun endOfRunClearOf(
        first: Int,
        box: Bounds,
    ): Int? {
        if (first % RUN_SEGMENTS != 0) return null
        val run = runs.getOrNull(first / RUN_SEGMENTS)
        return if (run == null || run.overlaps(box)) null else runEnd(first)
    }

    /** The point `metres` along the line, and the index of the last vertex before it. */
    fun pointAt(metres: Double): PlaceOnTrack {
        for (i in 1..points.lastIndex) {
            val segmentM = metresAt[i] - metresAt[i - 1]
            if (metresAt[i] >= metres && segmentM > 0) {
                val part = (metres - metresAt[i - 1]) / segmentM
                return PlaceOnTrack(between(points[i - 1], points[i], part), i - 1)
            }
        }
        return PlaceOnTrack(points.last(), max(0, points.lastIndex - 1))
    }

    /** The piece of the line between two places on it. None when the second is not past the first. */
    fun slice(
        fromM: Double,
        toM: Double,
    ): List<LngLat> {
        if (toM <= fromM) return emptyList()
        val first = pointAt(fromM)
        val last = pointAt(toM)
        val between = points.subList(first.vertexBefore + 1, last.vertexBefore + 1)
        return listOf(first.point) + between + last.point
    }

    /** Metres along the line to the point of it nearest `p`, the first when two are as near. */
    fun metresNearest(p: LngLat): Double {
        var bestM = Double.POSITIVE_INFINITY
        var foundM = 0.0
        for (i in 1..points.lastIndex) {
            val (a, b) = points[i - 1] to points[i]
            val awayM = pointToSegmentM(p, a, b)
            if (awayM < bestM) {
                bestM = awayM
                foundM = metresAt[i - 1] + haversine(a, nearestOnSegment(p, a, b))
            }
        }
        return foundM
    }

    private companion object {
        const val RUN_SEGMENTS = 16
    }
}

internal class PlaceOnTrack(
    val point: LngLat,
    val vertexBefore: Int,
)
