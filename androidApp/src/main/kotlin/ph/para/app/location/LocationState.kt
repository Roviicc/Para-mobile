package ph.para.app.location

import ph.para.shared.model.LngLat

/** What the app knows of where the commuter is. Everything but their dot works in every one. */
sealed interface LocationState {
    data object NotAsked : LocationState

    /** They would rather not say. */
    data object Refused : LocationState

    /** They said yes, and location is switched off for the whole phone. */
    data object TurnedOff : LocationState

    data object Looking : LocationState

    /**
     * @property accuracyM how far off the point may be, in metres: kilometres when told roughly.
     * @property speedMps in metres a second. Nought when the phone doesn't say.
     */
    data class At(
        val point: LngLat,
        val accuracyM: Float,
        val speedMps: Float = 0f,
    ) : LocationState {
        /** Without the point, so that no log or crash report carries it. */
        override fun toString(): String = "At"
    }
}
