package ph.para.app.shell

import kotlinx.serialization.Serializable

/** What is open over the map. The map itself is always there, and is not a destination. */
@Serializable
sealed interface Destination {
    /** Where the app opens: the routes. Nothing is under it. */
    @Serializable
    data object Routes : Destination

    /** The routes whose lines were tapped, where more than one runs. */
    @Serializable
    data class RoutesHere(
        val directionIds: List<String>,
    ) : Destination

    /**
     * A hintuan or terminal, by the box that is selected.
     *
     * @property isFlipped whether its routes are shown the other way round.
     */
    @Serializable
    data class Place(
        val hotspotId: String,
        val isFlipped: Boolean = false,
    ) : Destination

    /** One direction of a route, lit on the map. */
    @Serializable
    data class Route(
        val directionId: String,
    ) : Destination
}
