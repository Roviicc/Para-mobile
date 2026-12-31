package ph.para.shared.domain

import ph.para.shared.model.Hotspot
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
