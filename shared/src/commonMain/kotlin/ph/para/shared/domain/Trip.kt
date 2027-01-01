package ph.para.shared.domain

import ph.para.shared.model.Direction
import ph.para.shared.model.LngLat
import ph.para.shared.model.PublishedMap

/** Where a row of a trip has its dot on the map. */
public data class RowStop(
    val id: String,
    val label: String,
    val at: LngLat,
)

/**
 * A direction opened as a card: its timeline, its length, and the rides picked on it.
 *
 * Made once as the trip opens, on the overview, and again when its line file is read
 * ([withLineFile]). It walks the line past every box near it, so make it off the main thread.
 *
 * @param tipId on a loop, the row the trip leaves from. Null is the first its line passes.
 */
public class Trip(
    public val direction: Direction,
    map: PublishedMap,
    private val tipId: String? = null,
) {
    // Its stops are asked for here, so no tap on a row is what walks the line.
    private val ridden = RiddenLine(direction, map.hotspots).also { it.stops }
    private val track = ridden.track

    public val timeline: Timeline =
        timelineOf(ridden, linkedHotspots(direction, map.hotspots, map.links), tipId)

    /** Where the Start and the End lie along the line. */
    internal val span: Span = ridden.ends.let { Span(it.fromM, it.toM) }
    internal val lineM: Double = track.lengthM

    /**
     * The whole ride's metres, from the Start to the End. The index's length of the full line, so
     * an overview never prices it, less what the line runs before the Start and after the End.
     */
    public val metres: Double =
        (direction.metres ?: lineM) - span.fromM - (lineM - span.toM)

    /** Each row between the ends, where a ride to it ends, or at its box when the line misses it. */
    public val rowStops: List<RowStop> by lazy { timeline.between.mapNotNull(::stopAt) }

    /** The same of the rows before the Start and past the End. */
    public val stopsBeyond: List<RowStop> by lazy {
        (timeline.before + timeline.after).mapNotNull(::stopAt)
    }

    /** Where it starts on its line, which the line may run past. Null with no line. */
    public val startAt: LngLat? by lazy { originM(direction.route.isLoop)?.let(::pointAt) }

    /** Where it ends on its line. Null with no line, and on a loop, which ends where it starts. */
    public val endAt: LngLat? by lazy {
        if (direction.route.isLoop) null else pointAt(span.toM)
    }

    private fun stopAt(row: TimelineRow): RowStop? {
        val at = ridden.metresTo(row.id)?.let(::pointAt) ?: ridden.hotspot(row.id)?.point
        return at?.let { RowStop(id = row.id, label = row.label, at = it) }
    }

    private fun pointAt(metres: Double): LngLat? =
        if (track.points.size < 2) null else track.pointAt(metres).point

    /**
     * The ride from a row, or with a null `startId` from the trip's own Start, to `end`. An end
     * before the start is ridden back along the line, but on a loop on round to it. Null when only
     * the trip's own ends are picked, and when the line misses a picked row's box.
     */
    public fun ride(
        startId: String?,
        end: RideEnd,
    ): Ride? {
        if (track.points.size < 2 || (startId == null && end !is RideEnd.Row)) return null
        val isLoop = direction.route.isLoop
        val startM = if (startId == null) originM(isLoop) else ridden.metresTo(startId)
        val endM =
            when (end) {
                is RideEnd.Row -> ridden.metresTo(end.id)
                RideEnd.From -> originM(isLoop)
                RideEnd.To -> if (isLoop) tipM else span.toM
            }
        return when {
            startM == null || endM == null -> null
            isLoop -> rideRound(track, startM, endM)
            else -> rideAlong(track, startM, endM)
        }
    }

    /** The rows a picked ride leaves out, by their ids. */
    public fun rowsOutside(
        startId: String?,
        end: RideEnd,
    ): Set<String> = rowsOutsideRide(timeline, direction.route.isLoop, startId, end)

    private fun originM(isLoop: Boolean): Double? = if (isLoop) tipM else span.fromM

    /** Where a loop's trip leaves: its tip, or the first place it stops at, passed or beside it. */
    private val tipM: Double? by lazy {
        if (tipId == null) {
            val first = ridden.stops.minByOrNull { it.metres }
            val passed = first?.let { ridden.metresTo(it.hotspot.id) }
            (listOfNotNull(passed) + ridden.besideStops.map { it.metres }).minOrNull()
        } else {
            ridden.metresTo(tipId)
        }
    }
}
