package ph.para.shared.domain

import ph.para.shared.model.Direction
import ph.para.shared.model.Hotspot
import ph.para.shared.model.LngLat
import ph.para.shared.model.RailLine
import ph.para.shared.model.Route
import ph.para.shared.model.TransportMode

/** The word a commuter reads for a loop, where another route says where it goes. */
public const val LOOP_WORD: String = "Ikot"

internal const val FERRY_LINE = "PRFS"
private const val CAROUSEL_LINE = "EDSA-C"

/** Between a direction's two places, and between a route's. Written by the app, never typed. */
private const val DIRECTION_ARROW = " → "
private const val ROUTE_DASH = " – "

/** Whether a mode runs on a line of its own: a train, the ferry or the EDSA Carousel. */
internal fun isLineMode(mode: TransportMode): Boolean =
    when (mode) {
        TransportMode.Lrt, TransportMode.Mrt, TransportMode.Ferry, TransportMode.Busway -> true

        TransportMode.Jeepney,
        TransportMode.EJeepney,
        TransportMode.UvExpress,
        TransportMode.Bus,
        TransportMode.P2p,
        TransportMode.Tricycle,
        -> false
    }

/** The train line with this code, or null for the ferry, the Carousel and everything else. */
public fun railLineOf(code: String?): RailLine? = RailLine.entries.find { it.code == code }

internal fun railLineOf(direction: Direction): RailLine? = railLineOf(direction.route.routeCode)

/**
 * Whether a route stops at this hotspot, beyond passing it. A line stops only at its own stations.
 * A road route stops at every hintuan it passes, a train's station too, but never the ferry's.
 */
internal fun servedBy(
    hotspot: Hotspot,
    route: Route,
): Boolean {
    if (!isLineMode(route.mode)) return hotspot.line != FERRY_LINE
    val carousel = CAROUSEL_LINE.takeIf { route.mode == TransportMode.Busway }
    return hotspot.line != null && hotspot.line == (route.routeCode ?: carousel)
}

/** The points of a direction's line. None for a slot. */
internal val Direction.points: List<LngLat>
    get() = line?.points.orEmpty()

/** Whether a direction has a line to draw, and is not a slot. */
public fun isDrawn(direction: Direction): Boolean = direction.points.size > 1

/** The places a direction runs from and to, as its generated name says them. */
public data class DirectionEnds(
    val from: String,
    val to: String,
)

/**
 * The places a direction runs from and to. One with no name of its own reads its route's, the way
 * round it rides it. A loop has no ends: it reads its name, then the word for going round.
 */
public fun directionEnds(direction: Direction): DirectionEnds {
    val route = direction.route
    if (route.isLoop) return DirectionEnds(from = direction.name ?: route.name, to = LOOP_WORD)
    val (head, tail) = twoPlacesOf(route.name.substringBefore(" via "), ROUTE_DASH)
    val (from, to) = twoPlacesOf(direction.name.orEmpty(), DIRECTION_ARROW)
    return when {
        from.isNotEmpty() && to.isNotEmpty() -> DirectionEnds(from, to)
        direction.reversed -> DirectionEnds(from = tail, to = head)
        else -> DirectionEnds(from = head, to = tail)
    }
}

private fun twoPlacesOf(
    name: String,
    separator: String,
): Pair<String, String> {
    val places = name.split(separator)
    return places[0] to places.getOrElse(1) { "" }
}

/** The hotspots a direction runs from and to. Both null on a loop. */
public data class DirectionEndHotspots(
    val from: String?,
    val to: String?,
)

/** A direction's route's head and tail, the way round it rides them. */
public fun directionEndHotspots(direction: Direction): DirectionEndHotspots {
    val (head, tail) = direction.route.let { it.headHotspotId to it.tailHotspotId }
    return if (direction.reversed) {
        DirectionEndHotspots(from = tail, to = head)
    } else {
        DirectionEndHotspots(from = head, to = tail)
    }
}

/** A card's row in two parts: the place a direction goes to, and its route's via. */
public data class RowParts(
    val to: String,
    val via: String?,
)

/** Where a direction goes and its route's via, apart. A loop's name already holds its via. */
public fun directionRowParts(direction: Direction): RowParts {
    val via = direction.route.via?.trim()
    return RowParts(
        to = directionEnds(direction).to,
        via = via?.takeIf { it.isNotEmpty() && !direction.route.isLoop },
    )
}

/**
 * Whether a commuter can flag a direction down anywhere along its line. The trains, the ferry and
 * the busway are boarded only at their stations, and P2P at its terminals.
 */
public fun stopsAnywhere(direction: Direction): Boolean =
    !isLineMode(direction.route.mode) && direction.route.mode != TransportMode.P2p
