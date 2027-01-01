package ph.para.shared.domain

import ph.para.shared.model.Direction
import ph.para.shared.model.Hotspot
import ph.para.shared.model.HotspotKind
import ph.para.shared.model.LngLat

/** Closer than this, two places along a line are one. */
internal const val SAME_M = 1.0

/** One pass of a box a direction stops at. */
internal class StopPass(
    val hotspot: Hotspot,
    val span: Span,
)

/** Where a ride to a hotspot ends, in metres along the line. */
internal class Stop(
    val hotspot: Hotspot,
    val metres: Double,
)

/** A direction's line in the order it is ridden, whichever way it was drawn. */
public fun lineAsRidden(
    direction: Direction,
    hotspots: List<Hotspot>,
): List<LngLat> = RiddenLine(direction, hotspots).track.points

/**
 * A direction's line in the order it is ridden, whichever way it was drawn, and where it stops.
 * Everything a trip asks of its line is asked here, so each box is walked once.
 */
internal class RiddenLine(
    val direction: Direction,
    val hotspots: List<Hotspot>,
) {
    private val route = direction.route
    private val hotspotOf: Map<String, Hotspot> = hotspots.associateBy { it.id }

    /** The hotspots it leaves from and goes to. Neither on a loop. */
    val fromHotspot: Hotspot? = directionEndHotspots(direction).from?.let(hotspotOf::get)
    val toHotspot: Hotspot? = directionEndHotspots(direction).to?.let(hotspotOf::get)

    val isDrawnFromTheEnd: Boolean =
        isDrawn(direction) &&
            fromHotspot != null &&
            toHotspot != null &&
            isDrawnFromTheEnd(direction.points.first(), fromHotspot, toHotspot)

    val track: Track =
        Track(if (isDrawnFromTheEnd) direction.points.asReversed() else direction.points)

    /** Every pass of every box it stops at, box by box in the hotspots' order. */
    private val passesByBox: List<StopPass> by lazy {
        hotspots
            .filter { it.area != null && servedBy(it, route) }
            .flatMap { hotspot -> stopSpans(hotspot).map { StopPass(hotspot, it) } }
    }

    /** The first stop at each box it lists: a hintuan, and on a loop a terminal too. */
    val stops: List<Stop> by lazy {
        passesByBox
            .distinctBy { it.hotspot.id }
            .filter { it.hotspot.kind == HotspotKind.Hintuan || route.isLoop }
            .map { Stop(it.hotspot, it.span.middleM) }
    }

    /** Where its line file says it stops beside a box, at the middle of the stretch level with it. */
    val besideStops: List<Stop> by lazy {
        direction.pass?.beside.orEmpty().mapNotNull { beside ->
            val middleM = (beside.fromM + beside.toM) / 2
            hotspotOf[beside.hotspotId]?.let { box ->
                Stop(box, if (isDrawnFromTheEnd) track.lengthM - middleM else middleM)
            }
        }
    }

    val ends: EndsOnLine by lazy(::findEnds)

    fun hotspot(id: String?): Hotspot? = id?.let(hotspotOf::get)

    /** The places of its own ends, which no row between them stands for. */
    val endPlaces: Set<String> =
        setOfNotNull(fromHotspot, toHotspot).mapTo(mutableSetOf(), ::placeKey)

    /**
     * The passes of a box it stops at: every one for a box with no bound, else those going the
     * box's way, or with none those that are unclear. A box it is linked to keeps a pass whatever a
     * thinned line reads.
     */
    private fun stopSpans(hotspot: Hotspot): List<Span> {
        if (skipsBox(hotspot, direction)) return emptyList()
        val spans = passesOf(track, hotspotRing(hotspot)).map { it.span }
        val bound = hotspot.bound
        if (bound == null || isOwnEnd(hotspot, direction)) return spans
        val byWay = spans.groupBy { wayPast(track, it, bound, route.isLoop) }
        return byWay[WayPast.ItsWay]
            ?: byWay[WayPast.Unclear]
            ?: spans.takeIf { isLinked(hotspot, direction) }.orEmpty()
    }

    /**
     * The Start sits on the first box of its place that the line passes, and the End on the last of
     * its own. Each stays at the line's own first or last point when the line starts or stops in
     * that box, or passes none. Both stay when the End would come before the Start.
     */
    private fun findEnds(): EndsOnLine {
        val lineM = track.lengthM
        val passes = if (route.isLoop) emptyList() else passesByBox.sortedBy { it.span.middleM }
        val ofPlace = { own: Hotspot? ->
            passes.filter { own != null && placeKey(it.hotspot) == placeKey(own) }
        }
        val head = ofPlace(fromHotspot).firstOrNull()?.span?.takeIf { it.fromM > SAME_M }
        val tail = ofPlace(toHotspot).lastOrNull()?.span?.takeIf { it.toM < lineM - SAME_M }
        val fromM = head?.middleM ?: 0.0
        val toM = tail?.middleM ?: lineM
        val isRightWayRound = fromM <= toM
        return EndsOnLine(
            fromM = if (isRightWayRound) fromM else 0.0,
            toM = if (isRightWayRound) toM else lineM,
            passes = passes,
        )
    }

    /**
     * Where a ride to a row ends, in metres along the line: at the last stop of the row's own run.
     * A place the line passes no box of ends beside its box, if it stops there. Null for a row the
     * line misses.
     */
    fun metresTo(rowId: String): Double? {
        val row = hotspot(rowId)
        if (row == null || track.points.size < 2) return null
        val place = placeKey(row)
        val isOfPlace = { stop: Stop -> placeKey(stop.hotspot) == place }
        val own = stops.filter(isOfPlace).ifEmpty { besideStops.filter(isOfPlace) }
        return endOfRun(own, rowId, metresOfOthers(place))?.takeIf { it >= SAME_M }
    }

    /** Where it stops at places other than this one and its own ends. */
    private fun metresOfOthers(place: String): List<Double> =
        (stops + besideStops)
            .filter { stop -> placeKey(stop.hotspot).let { it != place && it !in endPlaces } }
            .map { it.metres }
}

/** Where a direction's Start and End lie along its line, and its passes in travel order. */
internal class EndsOnLine(
    val fromM: Double,
    val toM: Double,
    val passes: List<StopPass>,
)

/**
 * Whether a line was drawn from the far end of its ride: its first point is nearer where the ride
 * goes than where it leaves. The points run whichever way an editor drew them, so the ends decide.
 */
internal fun isDrawnFromTheEnd(
    lineStart: LngLat,
    from: Hotspot,
    to: Hotspot,
): Boolean = haversine(lineStart, to.point) < haversine(lineStart, from.point)

/**
 * The last stop of a row's own run, of its place's stops: from the row's box on through the place's
 * boxes reached one after another, until another place's stop (`others`) lies between two of them.
 * A place passed twice so has two rows, and each rides to its own. A row with no stop of its own
 * ends at the place's last.
 */
internal fun endOfRun(
    stops: List<Stop>,
    rowId: String,
    others: List<Double>,
): Double? {
    val sorted = stops.sortedBy { it.metres }
    val first = sorted.indexOfFirst { it.hotspot.id == rowId }
    if (first < 0) return sorted.lastOrNull()?.metres
    var last = first
    while (last < sorted.lastIndex) {
        val (here, next) = sorted[last].metres to sorted[last + 1].metres
        if (others.any { it > here && it < next }) break
        last++
    }
    return sorted[last].metres
}
