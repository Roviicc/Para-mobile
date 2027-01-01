package ph.para.shared.domain

import ph.para.shared.model.Direction
import ph.para.shared.model.Hotspot
import ph.para.shared.model.LngLat
import ph.para.shared.model.PublishedMap
import kotlin.math.max

/**
 * One way a route near goes, and where it is boarded.
 *
 * @property board the place its trip opens from: the nearest it boards at, however far.
 * @property place the place its card names: [board], or null when the ride is flagged down far from
 * it.
 * @property distanceM straight-line metres from the point to where it is boarded.
 * @property rideM metres it rides from there to where it goes. On a loop, the whole way round.
 */
public data class NearWay(
    val direction: Direction,
    val board: Hotspot,
    val place: Hotspot?,
    val distanceM: Double,
    val rideM: Double,
) {
    /** Without how far off it is, which may tell where the commuter stands. */
    override fun toString(): String = "NearWay(directionId=${direction.id})"
}

/** A route near, and the ways it can be caught, one or both, the nearest first. */
public data class NearRoute(
    val routeId: String,
    val ways: List<NearWay>,
)

/** About a five-minute walk, in a straight line. */
private const val NEARBY_RADIUS_M = 400.0

/** How far along the road a place still says where a ride is flagged down: about a long block. */
private const val NAMED_WITHIN_M = 150

/**
 * How far a route's end may stand from its line and still be where a ride starts. A terminal is
 * often some streets off the road, but a line that stops kilometres short is not drawn to its end.
 */
private const val END_REACH_M = 1000

/**
 * The routes a commuter can catch near a point, worked out on the phone from the map it holds.
 *
 * Keep one for as long as the map is the same: it works out where each direction is boarded once.
 */
public class RoutesNear(
    private val map: PublishedMap,
) {
    private val hotspotOf = map.hotspots.associateBy { it.id }
    private val directionsOf = map.directions.groupBy { it.routeId }

    /**
     * Where each drawn direction is boarded, by its id: each hotspot it is linked to, and the one
     * it leaves from, linked or not. Never a box of the place it goes to, where riders get off.
     */
    private val placesOf: Map<String, List<Hotspot>> by lazy {
        val drawn = map.directions.filter(::isDrawn)
        val byId = drawn.associateBy { it.id }
        val linked =
            map.links.mapNotNull { link ->
                val direction = byId[link.directionId]
                val box = hotspotOf[link.hotspotId]
                if (direction == null || box == null) null else direction to box
            }
        val boarded =
            linked.filterNot { (direction, box) -> isWhereItGoes(direction, box) } +
                drawn.mapNotNull { direction -> startOf(direction)?.let { direction to it } }
        // In the order the hotspots are first boarded at, which settles two exactly as near.
        val turnOf =
            boarded.map { (_, box) -> box.id }.distinct().withIndex().associate { (i, id) ->
                id to
                    i
            }
        boarded
            .groupBy({ (direction) -> direction.id }, { (_, box) -> box })
            .mapValues { (_, boxes) -> boxes.distinct().sortedBy { turnOf[it.id] } }
    }

    /** The places a direction is boarded at. */
    internal fun boardingPlaces(directionId: String): List<Hotspot> =
        placesOf[directionId].orEmpty()

    /**
     * The routes `isKept` keeps that can be caught within 400 m of `at`, the nearest first, each
     * once with every way it can be caught. A way that ends where the commuter stands is left out
     * while the route's other way leaves from there. Two ways as near go by `way`'s default.
     */
    public fun at(
        at: LngLat,
        isKept: (Direction) -> Boolean,
        way: WayRule,
    ): List<NearRoute> =
        map.directions
            .filter(isKept)
            .mapNotNull { nearWay(at, it) }
            .groupBy { it.direction.routeId }
            .map { (routeId, found) ->
                val route = directionsOf.getValue(routeId)
                // One that stops anywhere is boarded at a place only where its line ends.
                val leaving = found.filterNot { it.isAtItsEnd }
                NearRoute(
                    routeId = routeId,
                    ways =
                        leaving
                            .ifEmpty { found }
                            .map { it.way }
                            .sortedWith(
                                compareBy(
                                    { roundedWalkM(it.distanceM) },
                                    { way(it.direction, route) },
                                ),
                            ),
                )
            }.sortedWith(
                compareBy<NearRoute> { it.ways.first().distanceM }
                    .thenBy(personOrder) {
                        it.ways
                            .first()
                            .board.name
                    },
            )

    private class FoundWay(
        val way: NearWay,
        val isAtItsEnd: Boolean,
    ) {
        val direction: Direction
            get() = way.direction
    }

    private fun nearWay(
        at: LngLat,
        direction: Direction,
    ): FoundWay? {
        val board = nearestPlace(at, boardingPlaces(direction.id)) ?: return null
        val boardM = haversine(at, board.point)
        // Its line is split only where it can be near, which is the costly part.
        if (boardM > NEARBY_RADIUS_M && !passesNear(at, direction)) return null
        val ridden = RiddenLine(direction, map.hotspots)
        return boardingFrom(at, ridden, listOf(board.id))?.let { boarding ->
            val isAtAPlace = boarding.place != null
            val isNamed = isAtAPlace || haversine(boarding.at, board.point) <= NAMED_WITHIN_M
            FoundWay(
                way =
                    NearWay(
                        direction = direction,
                        board = board,
                        place = board.takeIf { isNamed },
                        distanceM = if (isAtAPlace) boardM else haversine(at, boarding.at),
                        rideM = rideMetres(ridden, boarding.ahead),
                    ),
                isAtItsEnd = isAtAPlace && stopsAnywhere(direction),
            ).takeIf { it.way.distanceM <= NEARBY_RADIUS_M }
        }
    }

    private fun startOf(direction: Direction): Hotspot? =
        directionEndHotspots(direction)
            .from
            ?.let(hotspotOf::get)
            ?.takeIf { start ->
                direction.points.zipWithNext().any { (a, b) ->
                    pointToSegmentM(start.point, a, b) <= END_REACH_M
                }
            }

    private fun isWhereItGoes(
        direction: Direction,
        box: Hotspot,
    ): Boolean {
        val to = directionEndHotspots(direction).to?.let(hotspotOf::get)
        return to != null && placeKey(to) == placeKey(box)
    }
}

/** Whether a direction that stops anywhere passes near a point, by the line the map holds. */
private fun passesNear(
    at: LngLat,
    direction: Direction,
): Boolean =
    stopsAnywhere(direction) &&
        boundsOf(direction.points).overlaps(boundsOf(listOf(at)).paddedBy(NEARBY_RADIUS_M)) &&
        direction.points.zipWithNext().any { (a, b) ->
            pointToSegmentM(at, a, b) <= NEARBY_RADIUS_M
        }

/**
 * The metres of the line ahead as far as the direction's End, on its full line, whose length the
 * index holds, so an overview's cut corners never price a ride.
 */
private fun rideMetres(
    ridden: RiddenLine,
    ahead: List<LngLat>,
): Double {
    val lineM = ridden.track.lengthM
    val toFullLine = if (lineM > 0) (ridden.direction.metres ?: lineM) / lineM else 1.0
    val pastTheEndM = lineM - ridden.ends.toM
    return max(0.0, Track(ahead).lengthM - pastTheEndM) * toFullLine
}
