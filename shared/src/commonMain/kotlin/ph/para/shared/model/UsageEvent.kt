package ph.para.shared.model

/**
 * All that the usage counts are ever told: that something happened. None says which trip, route or
 * place it was, where the commuter is, or what they typed. Whoever adds one keeps that promise.
 */
public sealed interface UsageEvent {
    /**
     * The app came to the front.
     *
     * @property isNewOpen it was started afresh, or had been away long enough.
     * @property isFreshStart its map has to be loaded anew.
     */
    public data class Opened(
        val isNewOpen: Boolean,
        val isFreshStart: Boolean,
    ) : UsageEvent

    /** The commuter touched the app. */
    public data object Used : UsageEvent

    /** The app is no longer in front. */
    public data object Left : UsageEvent

    /** A trip's card was up for long enough to be read. */
    public data object TripLookedUp : UsageEvent

    /** A trip was closed before that. */
    public data object TripClosedEarly : UsageEvent

    /** A card of routes was up for long enough to be read. Only a phone's first day tells. */
    public data object RoutesSeen : UsageEvent

    /** How the open search stands now. */
    public data class Searched(
        val outcome: SearchOutcome,
    ) : UsageEvent

    /** The search was closed, or another begins. */
    public data object SearchEnded : UsageEvent

    /** No route was near the commuter. There is no event for a route that was. */
    public data object NoneNear : UsageEvent

    /** The site was asked for the map, and nothing answered at all. */
    public data object Unanswered : UsageEvent

    /** Para's servers said that they are asked too much. */
    public data object Refused : UsageEvent

    /** How the map's load went after a fresh start. Null for one left too soon to say. */
    public data class MapTimed(
        val load: MapLoad?,
    ) : UsageEvent
}
