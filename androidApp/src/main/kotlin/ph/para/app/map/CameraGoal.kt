package ph.para.app.map

import ph.para.shared.model.LngLat

/**
 * Where the app takes the map by itself, once.
 *
 * No data class has a place in it, as it may say where the commuter is and no log is to carry that.
 */
internal sealed interface CameraGoal {
    /** Brings all these points into sight. */
    class TakeIn(
        val points: List<LngLat>,
    ) : CameraGoal

    /** Back onto the commuter, and kept on them. */
    data object Commuter : CameraGoal

    /** Back to where the commuter had it. */
    class BackTo(
        val camera: MapCamera,
    ) : CameraGoal
}
