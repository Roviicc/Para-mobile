package ph.para.shared.domain

import ph.para.shared.model.Bound
import ph.para.shared.model.Hotspot
import ph.para.shared.model.Livery
import ph.para.shared.model.TransportMode
import ph.para.shared.model.Vehicle

/** What a ride costs, as a card says it. */
public sealed interface CardFare {
    /** The ferry. */
    public data object Free : CardFare

    public data class Pesos(
        val regular: String,
    ) : CardFare
}

/**
 * One way a route near goes.
 *
 * @property to where it goes, or a loop's own name.
 * @property boardAt the place it is boarded at, when that is not the card's.
 * @property distance how far off that is, when the card's ways are not all at one spot.
 * @property fare null when nothing prices it.
 */
public data class NearWayRow(
    val way: NearWay,
    val to: String,
    val isLoop: Boolean,
    val bound: Bound?,
    val via: String?,
    val boardAt: String?,
    val distance: String?,
    val fare: CardFare?,
) {
    /** Without the distance, which may tell where the commuter stands. */
    override fun toString(): String = "NearWayRow(to=$to)"
}

/**
 * A route near, as its card shows it.
 *
 * @property distance how far off its nearest way is boarded.
 * @property place where that is. Null when the ride is flagged down far from any place.
 * @property stationCode the code on that station's signs.
 * @property vehicle its badge. Null for a ride the design draws none for.
 */
public data class NearRouteCard(
    val routeId: String,
    val livery: Livery,
    val vehicle: Vehicle?,
    val distance: String,
    val place: String?,
    val stationCode: String?,
    val rows: List<NearWayRow>,
) {
    /** No way of it has a fare yet, which the card says once. */
    val hasNoFare: Boolean
        get() = rows.all { it.fare == null }

    /** Without the distance, which may tell where the commuter stands. */
    override fun toString(): String = "NearRouteCard(routeId=$routeId)"
}

/** @param date the day it is in Manila, for the fares of that day. */
public fun nearRouteCard(
    route: NearRoute,
    fares: Fares,
    date: String,
): NearRouteCard {
    val nearest = route.ways.first()
    val place = nearest.place?.let(::hotspotLabel)
    val distance = distanceInWords(nearest.distanceM)
    val isOneSpot =
        route.ways.all {
            it.place?.let(::hotspotLabel) == place && distanceInWords(it.distanceM) == distance
        }
    return NearRouteCard(
        routeId = route.routeId,
        livery = liveryOf(nearest.direction),
        vehicle = vehicleOf(nearest.direction),
        distance = distance,
        place = place,
        stationCode = nearest.place?.let { codeAt(nearest, it) },
        rows =
            route.ways.map { way ->
                val parts = directionRowParts(way.direction)
                val isLoop = way.direction.route.isLoop
                NearWayRow(
                    way = way,
                    to = if (isLoop) directionEnds(way.direction).from else parts.to,
                    isLoop = isLoop,
                    bound = railBound(way.direction),
                    via = parts.via,
                    boardAt = way.place?.let(::hotspotLabel).takeIf { it != place },
                    distance = distanceInWords(way.distanceM).takeUnless { isOneSpot },
                    fare = fareOf(way, fares, date),
                )
            },
    )
}

private fun codeAt(
    way: NearWay,
    place: Hotspot,
): String? = railLineOf(way.direction)?.let { stationCode(it, hotspotLabel(place)) }

private fun fareOf(
    way: NearWay,
    fares: Fares,
    date: String,
): CardFare? {
    if (way.direction.route.mode == TransportMode.Ferry) return CardFare.Free
    val from = hotspotLabel(way.board)
    val to = directionEnds(way.direction).to
    return fares
        .ofRide(
            way.direction,
            way.rideM,
            from,
            to,
            date,
        )?.let { CardFare.Pesos(it.regular) }
}
