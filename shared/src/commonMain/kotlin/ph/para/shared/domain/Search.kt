package ph.para.shared.domain

import ph.para.shared.model.Direction
import ph.para.shared.model.Hotspot
import ph.para.shared.model.HotspotKind
import ph.para.shared.model.PublishedMap
import ph.para.shared.model.Vehicle

/** A route found by its name, its signboard or a place it ends at. */
public data class RouteMatch(
    val routeId: String,
    val name: String,
    val vehicle: Vehicle?,
    val directions: List<Direction>,
)

/** A place found by any of its names, with every box of it. */
public data class PlaceMatch(
    val label: String,
    val hotspots: List<Hotspot>,
) {
    /** The box whose card opens: the terminal where the place has one, else its first. */
    public val box: Hotspot
        get() = hotspots.firstOrNull { it.kind == HotspotKind.Terminal } ?: hotspots.first()
}

private class Found<T>(
    val match: T,
    val name: String,
    val quality: MatchQuality,
    val isByOtherName: Boolean = false,
)

/** What a search finds on one published map. Keep one for as long as the map is the same. */
public class MapSearch(
    map: PublishedMap,
) {
    private val hotspotOf = map.hotspots.associateBy { it.id }
    private val routes = map.directions.filter(::isDrawn).groupBy { it.routeId }
    private val places = map.hotspots.groupBy(::placeKey).values

    /** The routes, the best matches first, then by name. Nothing typed finds none. */
    public fun routes(
        typed: String,
        picks: Set<ModePick>,
    ): List<RouteMatch> {
        val query = foldForSearch(typed)
        return routes
            .mapNotNull { (routeId, all) ->
                val own = all.filter { passesModePicks(it, picks) }
                val first = own.firstOrNull() ?: return@mapNotNull null
                bestMatch(query, namesOf(first))?.let { (quality) ->
                    val name = first.route.name
                    Found(RouteMatch(routeId, name, vehicleOf(first), own), name, quality)
                }
            }.inOrder()
    }

    /** The places, the best matches first, those found by the name they are shown by before others. */
    public fun places(typed: String): List<PlaceMatch> {
        val query = foldForSearch(typed)
        return places
            .mapNotNull { boxes ->
                val label = hotspotLabel(boxes.first())
                val names = listOf(label) + boxes.flatMap { listOf(it.name) + it.aliases }
                bestMatch(query, names)?.let { (quality, name) ->
                    Found(PlaceMatch(label, boxes), label, quality, isByOtherName = name != label)
                }
            }.inOrder()
    }

    private fun namesOf(direction: Direction): List<String> {
        val route = direction.route
        val ends =
            listOfNotNull(
                route.headHotspotId,
                route.tailHotspotId,
            ).mapNotNull(hotspotOf::get)
        return listOfNotNull(route.name, route.signboard?.takeIf { it.isNotEmpty() }) +
            ends.flatMap { listOf(hotspotLabel(it), it.name) + it.aliases }
    }

    private fun <T> List<Found<T>>.inOrder(): List<T> =
        sortedWith(
            compareBy<Found<T>> { it.quality }
                .thenBy { it.isByOtherName }
                .thenBy(personOrder) { it.name },
        ).map { it.match }
}
