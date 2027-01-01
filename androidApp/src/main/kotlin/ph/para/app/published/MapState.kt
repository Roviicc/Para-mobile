package ph.para.app.published

import ph.para.shared.data.Freshness
import ph.para.shared.model.PublishedMap
import kotlin.time.Instant

/** The published map, as a screen shows it. */
sealed interface MapState {
    /** Nothing is kept on the phone, and the site has not answered yet. */
    data object Loading : MapState

    /**
     * @property freshness whether this is the site's own, or the copy kept from before.
     * @property daysOld whole days since it was published. Null when its date can't be read.
     * @property checkedAt when the site last said that it is the newest. Null when not known.
     * @property isTooOld whether that was so long ago that its routes and fares may have changed.
     */
    data class Ready(
        val map: PublishedMap,
        val freshness: Freshness,
        val daysOld: Int?,
        val checkedAt: Instant?,
        val isTooOld: Boolean,
    ) : MapState

    /** The map came, with no route on it to draw. */
    data object Empty : MapState

    data class Failed(
        val why: MapFailure,
    ) : MapState
}

enum class MapFailure {
    /** No answer, and no copy kept. Asking again may help. */
    Unavailable,

    /** The site is asked too often, and no copy is kept. The app asks again by itself. */
    Busy,

    /** The map is for a newer version of the app. Only an update helps. */
    TooNew,

    /** What the site gave is not a map this app can read. */
    Unreadable,
}
