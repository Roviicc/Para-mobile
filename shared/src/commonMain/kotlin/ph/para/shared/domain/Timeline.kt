package ph.para.shared.domain

import ph.para.shared.model.Direction
import ph.para.shared.model.Hotspot
import ph.para.shared.model.HotspotKind
import ph.para.shared.model.HotspotLink

/** One row of a trip's timeline: a place, by the first of its boxes the line reaches. */
public data class TimelineRow(
    val id: String,
    val label: String,
    val kind: HotspotKind,
)

/**
 * A direction as its string of places, in travel order.
 *
 * On a loop [from] and [to] are the same row, its tip: the trip goes round and comes back to it.
 *
 * @property before the hintuans the line passes before the Start, listed above it.
 * @property after those it passes past the End, listed under it.
 */
public data class Timeline(
    val from: TimelineRow?,
    val to: TimelineRow?,
    val before: List<TimelineRow>,
    val between: List<TimelineRow>,
    val after: List<TimelineRow>,
) {
    /** Every row, in the order the card lists them. */
    val rows: List<TimelineRow>
        get() = before + listOfNotNull(from) + between + listOfNotNull(to) + after
}

private fun rowOf(hotspot: Hotspot) =
    TimelineRow(id = hotspot.id, label = hotspotLabel(hotspot), kind = hotspot.kind)

/**
 * The hotspots a direction is linked to, in the order its line, as drawn, reaches them. Two met on
 * one part of the line have the same sequence, and go by how far along it their middles are.
 */
internal fun linkedHotspots(
    direction: Direction,
    hotspots: List<Hotspot>,
    links: List<HotspotLink>,
): List<Hotspot> {
    val hotspotOf = hotspots.associateBy { it.id }
    val linked =
        links.filter { it.directionId == direction.id }.mapNotNull { link ->
            hotspotOf[link.hotspotId]?.let { link.sequence to it }
        }
    val track = Track(direction.points)
    return linked
        .groupBy({ it.first }, { it.second })
        .entries
        .sortedBy { it.key }
        .flatMap { (_, met) ->
            if (met.size == 1) met else met.sortedBy { track.metresNearest(it.point) }
        }
}

/** One row a place: the boxes of a place passed one after another are its first box's row. */
private fun rowsOf(along: List<Hotspot>): List<TimelineRow> =
    along
        .filterIndexed { i, box -> i == 0 || placeKey(box) != placeKey(along[i - 1]) }
        .map(::rowOf)

/** A direction's timeline. `along` is what [linkedHotspots] gives. */
internal fun timelineOf(
    ridden: RiddenLine,
    along: List<Hotspot>,
    tipId: String?,
): Timeline {
    if (ridden.direction.route.isLoop) return loopTimeline(along, tipId)
    val between =
        along.filter { it.kind == HotspotKind.Hintuan && placeKey(it) !in ridden.endPlaces }
    val rows = rowsOf(if (ridden.isDrawnFromTheEnd) between.asReversed() else between)
    val timeline =
        Timeline(
            from = ridden.fromHotspot?.let(::rowOf),
            to = ridden.toHotspot?.let(::rowOf),
            before = emptyList(),
            between = rows,
            after = emptyList(),
        )
    return splitAtEnds(timeline, ridden)
}

/** The rows the line passes past its own ends, apart. A row it reaches neither way stays between. */
private fun splitAtEnds(
    timeline: Timeline,
    ridden: RiddenLine,
): Timeline {
    val ends = ridden.ends
    if (ends.fromM == 0.0 && ends.toM == ridden.track.lengthM) return timeline
    val stops = stopsPastEnds(timeline, ridden)
    val metresOf =
        timeline.between.associateWith { row ->
            val place = ridden.hotspot(row.id)?.let(::placeKey)
            val (own, others) = stops.partition { placeKey(it.hotspot) == place }
            endOfRun(own, row.id, others.map { it.metres })
        }
    val isBefore = { row: TimelineRow -> metresOf[row]?.let { it < ends.fromM } ?: false }
    val isAfter = { row: TimelineRow -> metresOf[row]?.let { it > ends.toM } ?: false }
    return timeline.copy(
        before = timeline.between.filter(isBefore),
        between = timeline.between.filterNot { isBefore(it) || isAfter(it) },
        after = timeline.between.filter(isAfter),
    )
}

/**
 * Every stop along the line but the ends' places: each hintuan at its box's first pass, and where
 * the line stops beside a row's box when it passes none of its place.
 */
private fun stopsPastEnds(
    timeline: Timeline,
    ridden: RiddenLine,
): List<Stop> {
    val stops =
        ridden.ends.passes
            .distinctBy { it.hotspot.id }
            .filter { it.hotspot.kind == HotspotKind.Hintuan }
            .filter { placeKey(it.hotspot) !in ridden.endPlaces }
            .mapTo(mutableListOf()) { Stop(it.hotspot, it.span.middleM) }
    for (box in timeline.between.mapNotNull { ridden.hotspot(it.id) }) {
        if (stops.none { placeKey(it.hotspot) == placeKey(box) }) {
            ridden.metresTo(box.id)?.let { stops += Stop(box, it) }
        }
    }
    return stops
}

/** A loop's rows in the order its line passes them. The place it starts and ends in is one row. */
internal fun loopRows(along: List<Hotspot>): List<TimelineRow> {
    val rows = rowsOf(along)
    val isOnePlaceAtTheSeam = rows.size > 1 && placeKey(along.first()) == placeKey(along.last())
    return if (isOnePlaceAtTheSeam) rows.dropLast(1) else rows
}

/** A loop's trip leaves from its tip and comes back to it. No tip, or one it has not, is the first. */
private fun loopTimeline(
    along: List<Hotspot>,
    tipId: String?,
): Timeline {
    val rows = loopRows(along)
    val at = tipIndex(rows, along, tipId)
    val tip = rows.getOrNull(at)
    return Timeline(
        from = tip,
        to = tip,
        before = emptyList(),
        between = rows.drop(at + 1) + rows.take(at),
        after = emptyList(),
    )
}

/** The tip's own row first, since a place passed twice has two. Else another box of its place's. */
private fun tipIndex(
    rows: List<TimelineRow>,
    along: List<Hotspot>,
    tipId: String?,
): Int {
    val placeOf = along.associate { it.id to placeKey(it) }
    val exact = rows.indexOfFirst { it.id == tipId }
    val ofPlace = placeOf[tipId]?.let { tip -> rows.indexOfFirst { placeOf[it.id] == tip } }
    return if (exact >= 0) exact else maxOf(0, ofPlace ?: 0)
}
