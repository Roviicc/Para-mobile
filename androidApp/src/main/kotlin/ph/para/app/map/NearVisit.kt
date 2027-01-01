package ph.para.app.map

import kotlin.math.abs

/** Nearer than this, in degrees and in zoom, two cameras are one. */
private const val SAME_DEGREES = 1e-5
private const val SAME_ZOOM = 0.01

/** Where the map was as a route near was opened. */
private sealed interface WayBack {
    /** On the commuter, whose the list was. */
    data object Commuter : WayBack

    /** Where they had moved it: the middle that the list was measured from. */
    class Camera(
        val camera: MapCamera,
    ) : WayBack
}

/**
 * A look at routes opened from the routes near: from the first one opened until the map is back where
 * they are listed from.
 */
internal class NearVisit {
    private var wayBack: WayBack? = null

    /** A card is open. Once none is, the map goes back. */
    private var isOpen = false

    /** Where the map rests meanwhile is no place to list the routes near from. */
    val isOn: Boolean
        get() = wayBack != null

    /** @param camera where the map is, when the list is not the commuter's. */
    fun open(camera: MapCamera?) {
        isOpen = true
        // Still on its way back from another one, the map goes back to where it was before both.
        if (wayBack == null) wayBack = camera?.let(WayBack::Camera) ?: WayBack.Commuter
    }

    /**
     * No card is open.
     *
     * @return where the map goes back to, if it is away.
     */
    fun close(): CameraGoal? {
        isOpen = false
        return when (val back = wayBack) {
            null -> null
            WayBack.Commuter -> CameraGoal.Commuter
            is WayBack.Camera -> CameraGoal.BackTo(back.camera)
        }
    }

    /** The map is kept on the commuter. With a card open, they are what it goes back to. */
    fun onFollowing() {
        wayBack = WayBack.Commuter.takeIf { isOpen && isOn }
    }

    /** The map came to rest, which may also be short of where it was going. */
    fun onRest(camera: MapCamera) {
        val back = wayBack as? WayBack.Camera
        if (!isOpen && back != null && camera.isAt(back.camera)) wayBack = null
    }

    /** The commuter, or another move, took the map elsewhere on its way back. */
    fun onTakenElsewhere() {
        if (!isOpen) wayBack = null
    }
}

private fun MapCamera.isAt(other: MapCamera): Boolean =
    abs(middle.lng - other.middle.lng) < SAME_DEGREES &&
        abs(middle.lat - other.middle.lat) < SAME_DEGREES &&
        abs(zoom - other.zoom) < SAME_ZOOM
