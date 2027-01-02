package ph.para.app.map

import ph.para.app.location.MapFollow
import ph.para.shared.model.LngLat
import kotlin.math.max

/** How long the map takes to turn to a new heading, where nothing else moves it. */
internal const val TURN_MS = 200

/** What the map is kept on. Not a data class, so that no log carries where they are. */
internal class CommuterView(
    val at: LngLat,
    val follow: MapFollow,
    val heading: Float?,
    val room: MapRoom,
)

/**
 * How the map is taken to the commuter, from fix to fix and from turn to turn (the website's
 * use-follow-camera.ts). The whole view each time, as one that cuts another short would otherwise
 * leave the zoom or the turn halfway.
 *
 * @param ownZoom how close it was before the phone was turned.
 * @param nowMs a clock that only goes on.
 */
internal class CommuterCamera(
    ownZoom: Double? = null,
    private val nowMs: () -> Long,
) {
    private var last: CommuterView? = null

    /** How close, north up. Chosen once as it sets out, and kept while the map turns with them. */
    var ownZoom: Double? = ownZoom
        private set

    /** When the move for a tap or a fix is over. A turn on the way takes what is left of it. */
    private var movesUntil = 0L

    /** It was sent to them, and has not been let go since. */
    val isOnWay: Boolean
        get() = last != null

    /** @param isLetGo and not only lost: the phone may yet say again where they are. */
    fun leave(isLetGo: Boolean) {
        last = null
        if (isLetGo) ownZoom = null
    }

    /** A tap asked for it: it comes from elsewhere, or is turned another way. */
    fun isAsked(view: CommuterView): Boolean = last?.follow != view.follow

    /** The sheet has the map, and takes it there. */
    fun onSheetTakes(view: CommuterView) {
        last = view
    }

    /** Sends it there. Returns how long that is to take. */
    fun msTo(view: CommuterView): Int {
        val from = last
        last = view
        val isInSameRoom = from?.follow == view.follow && from.room == view.room
        val now = nowMs()
        if (isInSameRoom && from.at == view.at && from.heading != view.heading) {
            return max(TURN_MS, (movesUntil - now).toInt())
        }
        val ms = if (isInSameRoom) FOLLOW_MS else TO_COMMUTER_MS
        movesUntil = now + ms
        return ms
    }

    /** @param now where the map is. */
    fun cameraOn(
        view: CommuterView,
        now: MapCamera,
    ): MapCamera {
        val kept = ownZoom ?: zoomToCommuter(now.zoom).also { ownZoom = it }
        val isFacing = view.follow == MapFollow.Facing
        return MapCamera(
            middle = view.at,
            zoom = if (isFacing) STREETS_ZOOM else kept,
            bearing = if (isFacing) view.heading?.toDouble() ?: now.bearing else 0.0,
        )
    }
}
