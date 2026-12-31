package ph.para.shared.domain

import ph.para.shared.model.CommuterWhere
import ph.para.shared.model.Direction
import ph.para.shared.model.Hotspot
import ph.para.shared.model.PublishedMap

/** A fix vaguer than this says nothing about which place is nearest. */
private const val MAX_ACCURACY_M = 200

/** A commuter farther than this from every box of a loop is nowhere near it. */
private const val MAX_DISTANCE_M = 1000

/**
 * The row a loop's trip leaves from: the place it was opened from, else the one nearest the
 * commuter, else the first its line passes. Null for a loop with no places. Choose it once, as the
 * trip opens, so nothing moves under the rider.
 */
public fun loopTip(
    direction: Direction,
    map: PublishedMap,
    where: CommuterWhere?,
    openedFrom: Hotspot?,
): String? {
    val along = linkedHotspots(direction, map.hotspots, map.links)
    val rows = loopRows(along)
    val placeOf = along.associate { it.id to placeKey(it) }
    // The last row of a place passed twice, as on the website.
    val rowOf = { box: Hotspot -> rows.lastOrNull { placeOf[it.id] == placeKey(box) } }
    val row = openedFrom?.let(rowOf) ?: nearestTo(where, along)?.let(rowOf) ?: rows.firstOrNull()
    return row?.id
}

private fun nearestTo(
    where: CommuterWhere?,
    along: List<Hotspot>,
): Hotspot? =
    where
        ?.takeIf { it.accuracyM <= MAX_ACCURACY_M }
        ?.let { along.minByOrNull { box -> haversine(box.point, it.at) } }
        ?.takeIf { haversine(it.point, where.at) <= MAX_DISTANCE_M }
