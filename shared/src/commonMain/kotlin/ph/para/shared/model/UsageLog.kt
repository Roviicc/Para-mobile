package ph.para.shared.model

import kotlinx.serialization.Serializable

/** What came of a search so far. */
@Serializable
public enum class SearchOutcome {
    Found,
    Nothing,

    /** A result was opened, so it found something whatever is typed after. */
    Picked,
}

/** Whether the first time the app was started afresh this day has been timed. */
@Serializable
public enum class MapTiming { NotStarted, Running, Over }

/**
 * The open the app is in.
 *
 * @property isCounted false for one past the day's ceiling. What happens in it is not counted either,
 *   so that a part keeps its share of the whole.
 */
@Serializable
public data class ThisOpen(
    val isCounted: Boolean,
    val isOffline: Boolean = false,
    val isNearEmpty: Boolean = false,
)

/**
 * The numbers of the day being counted.
 *
 * @property search the search that is still open, which is in no number yet.
 */
@Serializable
public data class DayCounts(
    val day: ManilaDay,
    val version: String,
    val isWeekFirst: Boolean,
    val firstDay: FirstDay?,
    val opens: Int = 0,
    val opensOffline: Int = 0,
    val trips: Int = 0,
    val tripsShort: Int = 0,
    val searches: Int = 0,
    val searchesNone: Int = 0,
    val nearEmpty: Int = 0,
    val refused: Int = 0,
    val mapLoad: MapLoad? = null,
    val isStale: Boolean = false,
    val thisOpen: ThisOpen = ThisOpen(isCounted = false),
    val search: SearchOutcome? = null,
    val mapTiming: MapTiming = MapTiming.NotStarted,
)

/**
 * All that the phone keeps for the usage counts. It has no list of what was opened, and no times.
 *
 * @property counting null when no day has been opened since the last was made into a note.
 * @property unsent the notes of days that are over, the oldest first.
 * @property hasOpenedBefore stays once the first day is counted, so that there is no second.
 * @property lastWeek the Monday of the week last counted, so that it isn't counted again.
 * @property isOff the commuter turned the counts off. Then only the two marks above are kept beside it.
 */
@Serializable
public data class UsageLog(
    val counting: DayCounts? = null,
    val unsent: List<UsageNote> = emptyList(),
    val hasOpenedBefore: Boolean = false,
    val lastWeek: ManilaDay? = null,
    val isOff: Boolean = false,
)
