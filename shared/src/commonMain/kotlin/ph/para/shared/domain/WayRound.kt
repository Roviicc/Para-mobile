package ph.para.shared.domain

import ph.para.shared.model.Bound
import ph.para.shared.model.Direction
import ph.para.shared.model.LngLat
import ph.para.shared.model.haversine
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos

/*
 * Which way round the map shows each route. By default a route leaves from the end nearer the
 * commuter. With no place for them, or neither end clearly nearer, it leaves from its north end, or
 * its east end when it runs mainly east-west. Vice Versa turns every route.
 */

/**
 * Whether `direction` is its route's way back, for lists and the idle map: false on the way shown
 * by default. `all` holds the route's other direction too, for when its own is a slot.
 */
public typealias WayRule = (direction: Direction, all: List<Direction>) -> Boolean

/** How much nearer the commuter one end must be to decide, so a few steps never turn a route. */
private const val NEARER_BY_M = 500

/** Half a turn in degrees, twice: the cosine is of two latitudes' mean. */
private const val TWO_HALF_TURNS_DEG = 360

private class RouteEnds(
    val head: LngLat,
    val tail: LngLat,
)

/** The rule from `near`, where the commuter was as the list was built. */
public fun compassWay(near: LngLat?): WayRule =
    { direction, all ->
        val ends = routeEnds(all.filter { it.routeId == direction.routeId })
        direction.reversed != (ends != null && startsAtTail(ends, near))
    }

/**
 * A route's ends, both read off one of its lines so its two directions are decided alike. Null for
 * a loop, and for a route with nothing drawn.
 */
private fun routeEnds(route: List<Direction>): RouteEnds? {
    val drawn = route.filter(::isDrawn)
    val direction = drawn.find { !it.reversed } ?: drawn.firstOrNull()
    if (direction == null || direction.route.isLoop) return null
    val (first, last) = direction.points.let { it.first() to it.last() }
    return if (direction.reversed) RouteEnds(last, first) else RouteEnds(first, last)
}

private fun startsAtTail(
    ends: RouteEnds,
    near: LngLat?,
): Boolean {
    if (near != null) {
        val tailNearerBy = haversine(near, ends.head) - haversine(near, ends.tail)
        if (abs(tailNearerBy) >= NEARER_BY_M) return tailNearerBy > 0
    }
    return when (boundBetween(ends.head, ends.tail)) {
        Bound.Northbound, Bound.Eastbound -> true
        Bound.Southbound, Bound.Westbound, null -> false
    }
}

/** The larger part of the step between two points. An exact diagonal goes north or south. */
private fun boundBetween(
    from: LngLat,
    to: LngLat,
): Bound? {
    val east = (to.lng - from.lng) * cos((from.lat + to.lat) * PI / TWO_HALF_TURNS_DEG)
    val north = to.lat - from.lat
    return when {
        east == 0.0 && north == 0.0 -> null
        abs(north) >= abs(east) -> if (north > 0) Bound.Northbound else Bound.Southbound
        else -> if (east > 0) Bound.Eastbound else Bound.Westbound
    }
}

/**
 * The drawn directions the idle map shows, one a route, in the order given: each route's default
 * way by `way`, so the map and the cards never disagree, or the only way it is drawn.
 */
public fun restingDirections(
    directions: List<Direction>,
    way: WayRule,
): List<Direction> {
    val shown =
        directions.groupBy { it.routeId }.values.mapNotNullTo(mutableSetOf()) { route ->
            val drawn = route.filter(::isDrawn)
            val resting = drawn.find { if (it.route.isLoop) !it.reversed else !way(it, route) }
            (resting ?: drawn.firstOrNull())?.id
        }
    return directions.filter { it.id in shown }
}

/** The route's other direction, drawn or not. Null for a loop. */
public fun otherDirection(
    all: List<Direction>,
    of: Direction,
): Direction? = all.find { it.routeId == of.routeId && it.id != of.id }

/**
 * Every direction of the routes that share a head or a tail with `of`'s, its own route's first. A
 * route that only starts where this one ends is not among them: that is a change of jeep.
 */
public fun sharingAnEnd(
    all: List<Direction>,
    of: Direction,
): List<Direction> {
    val (own, others) = all.partition { it.routeId == of.routeId }
    val head = of.route.headHotspotId
    val tail = of.route.tailHotspotId
    return own +
        others.filter {
            (!head.isNullOrEmpty() && it.route.headHotspotId == head) ||
                (!tail.isNullOrEmpty() && it.route.tailHotspotId == tail)
        }
}
