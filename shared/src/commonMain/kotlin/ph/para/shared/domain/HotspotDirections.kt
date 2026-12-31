package ph.para.shared.domain

import ph.para.shared.model.Direction
import ph.para.shared.model.Hotspot
import ph.para.shared.model.HotspotKind
import ph.para.shared.model.HotspotLink

/** The hotspots, each with a bound told which directions stop at it. */
internal fun withDirections(
    hotspots: List<Hotspot>,
    links: List<HotspotLink>,
): List<Hotspot> {
    if (hotspots.none { it.bound != null }) return hotspots
    val linked = links.groupBy({ it.hotspotId }, { it.directionId })
    return hotspots.map { hotspot ->
        if (hotspot.bound == null) {
            hotspot
        } else {
            hotspot.copy(directionIds = linked[hotspot.id].orEmpty().toSet())
        }
    }
}

/** Whether the box is the direction's own start or end, which take no notice of a bound. */
internal fun isOwnEnd(
    hotspot: Hotspot,
    direction: Direction,
): Boolean =
    direction.route.let { hotspot.id == it.headHotspotId || hotspot.id == it.tailHotspotId }

/** Whether the direction is linked to the box. Taken as so when the links say nothing. */
internal fun isLinked(
    hotspot: Hotspot,
    direction: Direction,
): Boolean = hotspot.directionIds?.contains(direction.id) ?: true

/**
 * Whether the links say the direction goes past this box without stopping, the box being bound the
 * other way. They say it of hintuans, and of a loop's terminals. Any other terminal's links are an
 * editor's, and say nothing of the way a line goes.
 */
internal fun skipsBox(
    hotspot: Hotspot,
    direction: Direction,
): Boolean =
    !isLinked(hotspot, direction) &&
        !isOwnEnd(hotspot, direction) &&
        (hotspot.kind == HotspotKind.Hintuan || direction.route.isLoop)
