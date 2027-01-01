package ph.para.shared.domain

import ph.para.shared.model.Direction
import ph.para.shared.model.Hotspot
import ph.para.shared.model.HotspotLink

/** The hotspot the most routes stop at, the first of them on a tie. Where the map opens. */
public fun busiestHotspot(
    hotspots: List<Hotspot>,
    links: List<HotspotLink>,
    directions: List<Direction>,
): Hotspot? {
    val routeOf = directions.associate { it.id to it.routeId }
    val routesAt =
        links.groupBy({ it.hotspotId }, { routeOf[it.directionId] }).mapValues { (_, routes) ->
            routes.filterNotNull().distinct().size
        }
    return hotspots.filter { (routesAt[it.id] ?: 0) > 0 }.maxByOrNull { routesAt.getValue(it.id) }
}
