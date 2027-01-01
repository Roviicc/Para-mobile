package ph.para.app.location

import kotlinx.coroutines.flow.Flow
import ph.para.shared.model.LngLat

/** What the phone says of where it is. */
sealed interface LocationUpdate {
    /**
     * @property accuracyM the true place is likely within this many metres.
     * @property speedMps in metres a second. Nought when the phone doesn't say.
     */
    data class At(
        val point: LngLat,
        val accuracyM: Float,
        val speedMps: Float = 0f,
    ) : LocationUpdate {
        /** Without the point, so that no log or crash report carries it. */
        override fun toString(): String = "At"
    }

    /** Location is switched off for the whole phone. */
    data object TurnedOff : LocationUpdate

    /** It was switched on again, and no place has come yet. */
    data object TurnedOn : LocationUpdate
}

/** Where the phone is. What it gives stays on the phone: it goes in no request and no log. */
interface LocationSource {
    /** Whether the commuter lets the app read it, exactly or roughly. */
    fun isAllowed(): Boolean

    /** Reads it for as long as this is collected, and no longer. Only while [isAllowed]. */
    fun updates(): Flow<LocationUpdate>
}
