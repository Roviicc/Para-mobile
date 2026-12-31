package ph.para.shared.domain

import ph.para.shared.model.Bound
import ph.para.shared.model.Direction
import ph.para.shared.model.HotspotLink
import ph.para.shared.model.Livery
import ph.para.shared.model.Vehicle

/** One direction on a card: where it goes, and its route's via. */
public data class CardRow(
    val direction: Direction,
    val to: String,
    val via: String?,
)

/**
 * A place, and the drawn directions that leave it by one kind of ride.
 *
 * @property card tells it from the others in its list, and is what a pick keeps.
 * @property railway a line's card's line. Null on a road vehicle's.
 * @property vehicle its badge. Null for a ride the design draws none for.
 * @property bound a train's or the Carousel's. Null when the line does not know an end.
 */
public data class RouteCard(
    val card: String,
    val from: String,
    val railway: Vehicle?,
    val livery: Livery,
    val vehicle: Vehicle?,
    val bound: Bound?,
    val rows: List<CardRow>,
)

/** Which directions a list of routes lists. */
public enum class Listing {
    /** The way round shown, alone. */
    WayRound,

    /** Every line: a route with nothing drawn the way round shown is listed by its other way. */
    EveryLine,
}

/** A place, and the directions that leave it. */
private class Departures(
    val from: String,
    val directions: List<Direction>,
)

/**
 * The cards a list shows one way round: a card for each place, kind of ride, train line and bound.
 * They run by mode, the jeeps first and the trains and ferry last, each mode in the order met.
 */
public fun routeCards(
    directions: List<Direction>,
    isBack: Boolean,
    listing: Listing,
    way: WayRule,
): List<RouteCard> {
    val departures =
        when (listing) {
            Listing.WayRound -> drawnDepartures(directions, isBack, way)
            Listing.EveryLine -> everyLineDepartures(directions, isBack, way)
        }
    return departures.flatMap(::cardsOf).sortedBy(::rankOf)
}

private fun cardsOf(place: Departures): List<RouteCard> =
    place.directions.groupBy { cardKey(place.from, it) }.map { (card, directions) ->
        val first = directions.first()
        val railway = railwayOf(first)
        RouteCard(
            card = card,
            from = place.from,
            railway = railway,
            livery = liveryOf(first),
            vehicle = vehicleOf(first),
            bound = railway?.let { railBound(first) },
            rows =
                directions.map {
                    val row = directionRowParts(it)
                    CardRow(direction = it, to = row.to, via = row.via)
                },
        )
    }

private fun cardKey(
    from: String,
    direction: Direction,
): String {
    val railway = railwayOf(direction)
    if (railway != null) return "$from|${railway.label}|${railBound(direction)?.name.orEmpty()}"
    val road = "$from|${liveryOf(direction).name}"
    // A ride with no badge stands apart from the one whose colours it borrows.
    return if (vehicleOf(direction) == null) "$road|${direction.route.mode.name}" else road
}

private fun rankOf(card: RouteCard): Int =
    when (card.railway) {
        null -> card.livery.ordinal

        Vehicle.Ferry -> Livery.entries.size + 1

        Vehicle.Lrt1, Vehicle.Lrt2, Vehicle.Mrt3, Vehicle.EdsaCarousel -> Livery.entries.size

        // No road vehicle is a railway.
        Vehicle.Jeepney, Vehicle.EJeep, Vehicle.Bus, Vehicle.UvExpress -> card.livery.ordinal
    }

/** The drawn directions one way round, by the place each leaves from, in the order met. */
private fun drawnDepartures(
    directions: List<Direction>,
    isBack: Boolean,
    way: WayRule,
): List<Departures> {
    val chosen =
        directions.groupBy { it.routeId }.values.mapNotNull { route ->
            // A loop has no way back: it is listed both ways round.
            route.find { it.route.isLoop || way(it, route) == isBack }
        }
    // Gathered with the slots in, so a place keeps its turn whichever of its directions is drawn.
    return byPlace(chosen)
        .map { Departures(it.from, it.directions.filter(::isDrawn)) }
        .filter { it.directions.isNotEmpty() }
}

/** Whether any of these directions is drawn the way round asked for. */
internal fun hasDepartures(
    directions: List<Direction>,
    isBack: Boolean,
    way: WayRule,
): Boolean = drawnDepartures(directions, isBack, way).isNotEmpty()

private fun everyLineDepartures(
    directions: List<Direction>,
    isBack: Boolean,
    way: WayRule,
): List<Departures> =
    byPlace(
        directions.groupBy { it.routeId }.values.mapNotNull { route ->
            val drawn = route.filter(::isDrawn)
            drawn.find { it.route.isLoop || way(it, route) == isBack } ?: drawn.firstOrNull()
        },
    )

private fun byPlace(chosen: List<Direction>): List<Departures> =
    chosen
        // A loop is its own place, never the one a route of the same name leaves from.
        .groupBy { it.route.isLoop to directionEnds(it).from.lowercase() }
        .values
        .map { Departures(from = directionEnds(it.first()).from, directions = it) }

/** A lookup of the directions that stop at a hotspot, in the order of their links. */
public fun directionsAtHotspots(
    directions: List<Direction>,
    links: List<HotspotLink>,
): (hotspotId: String) -> List<Direction> {
    val byId = directions.associateBy { it.id }
    val linksAt = links.groupBy { it.hotspotId }
    return { hotspotId ->
        linksAt[hotspotId]
            .orEmpty()
            .sortedBy { it.sequence }
            .mapNotNull { byId[it.directionId] }
    }
}
