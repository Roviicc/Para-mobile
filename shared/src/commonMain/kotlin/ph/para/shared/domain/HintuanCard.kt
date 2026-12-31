package ph.para.shared.domain

import ph.para.shared.model.Hotspot
import ph.para.shared.model.PublishedMap

/**
 * What a hotspot's card shows.
 *
 * @property boxes a row for each box of the place.
 * @property isTheWayBack whether the cards show the routes' way back.
 * @property cards the route cards under the boxes, in order.
 * @property switchTo the box SWITCH moves to, this one or another of the place. Null when it can't.
 */
public data class HintuanCard(
    val boxes: List<PlaceBox>,
    val isTheWayBack: Boolean,
    val cards: List<RouteCard>,
    val switchTo: Hotspot?,
)

/**
 * The card of a hotspot. One a newer map no longer has keeps its own row, with no routes of its own.
 *
 * Its routes are the box's own, or with no box selected (`isWholePlace`) those of every box of the
 * place. They show the way round asked for (`isFlipped`) when they run both ways, else the one way
 * they run. Which way is which goes by the compass, wherever the commuter is.
 */
public fun hintuanCard(
    hotspot: Hotspot,
    map: PublishedMap,
    isWholePlace: Boolean,
    isFlipped: Boolean,
): HintuanCard {
    val compass = compassWay(near = null)
    // Read from all of a route's directions, not only those at the box: a box passed one way holds
    // one, and the rule reads a route's ends off its outbound line where there is one.
    val way: WayRule = { direction, _ -> compass(direction, map.directions) }
    val isOnTheMap = map.hotspots.any { it.id == hotspot.id }
    val boxes =
        placeBoxes(hotspot, if (isOnTheMap) map.hotspots else listOf(hotspot) + map.hotspots)
    val directionsAt = directionsAtHotspots(map.directions, map.links)

    // A loop is passed both ways round, so it never decides which way a box is passed.
    val twoEndedAt = { box: Hotspot -> directionsAt(box.id).filterNot { it.route.isLoop } }
    val routes =
        if (isWholePlace) {
            boxes.flatMap { directionsAt(it.box.id) }.distinctBy { it.id }
        } else {
            directionsAt(hotspot.id)
        }
    val twoEnded = routes.filterNot { it.route.isLoop }
    val runsBack = hasDepartures(twoEnded, isBack = true, way)
    val runsBothWays = runsBack && hasDepartures(twoEnded, isBack = false, way)
    val isTheWayBack = if (runsBothWays) isFlipped else runsBack
    return HintuanCard(
        boxes = boxes,
        isTheWayBack = isTheWayBack,
        cards = routeCards(routes, isTheWayBack, Listing.WayRound, way),
        switchTo =
            when {
                runsBothWays -> {
                    hotspot
                }

                isWholePlace -> {
                    null
                }

                else -> {
                    boxTheOtherWay(hotspot, boxes.map { it.box }) { box ->
                        hasDepartures(twoEndedAt(box), isBack = !isTheWayBack, way)
                    }
                }
            },
    )
}
