package ph.para.app.map

import ph.para.app.location.turnBetween
import ph.para.shared.model.LngLat
import kotlin.math.max
import kotlin.math.min

/*
 * The arithmetic of the map following a sheet (the website's sheet-follow-camera.ts): no map and no
 * screen. Lengths are in dp, and a height is how much of the map the sheet covers, up from its foot.
 */

/** How long the camera takes to catch up, where it did not start on what it is to keep in the middle. */
internal const val CATCH_UP_MS = 250

/** The closest a trip taken in whole is shown, and a place too. */
internal const val TRIP_ZOOM = 16.0

/** The room left round what is taken in whole, for its labels too. */
private const val MARGIN_DP = 48.0

/** The least map that anything is taken in whole in. The margins give way for it. */
private const val LEAST_ROOM_DP = 48.0

/** With less map than this over the sheet, a trip is framed as if the sheet stood lower. */
private const val TRIP_ROOM_DP = LEAST_ROOM_DP + 2 * MARGIN_DP

/** The highest sheet, as a share of the map, that a trip is fitted again above. */
private const val TRIP_FITTED_SHARE = 0.7

/** The part of the map that no status bar or panel covers, in dp. A sheet may cover some of it. */
internal class MapSize(
    val wide: Double,
    val tall: Double,
)

/**
 * The camera as a sheet has it.
 *
 * @property camera its middle is in the middle of what shows above [above].
 * @property above how much the camera stands clear of at the map's foot.
 */
internal class SheetCamera(
    val camera: MapCamera,
    val above: Double,
)

/** How far a camera was from where it should be. It is closed a part at a time. */
internal class CameraGap(
    from: SheetCamera,
    to: SheetCamera,
) {
    private val lng = from.camera.middle.lng - to.camera.middle.lng
    private val lat = from.camera.middle.lat - to.camera.middle.lat
    private val zoom = from.camera.zoom - to.camera.zoom
    private val bearing = turnBetween(to.camera.bearing, from.camera.bearing)
    private val above = from.above - to.above

    /** @param left how much of the gap is left. */
    fun before(
        to: SheetCamera,
        left: Double,
    ): SheetCamera {
        val middle = to.camera.middle
        return SheetCamera(
            to.camera.copy(
                middle = LngLat(lng = middle.lng + lng * left, lat = middle.lat + lat * left),
                zoom = to.camera.zoom + zoom * left,
                bearing = to.camera.bearing + bearing * left,
            ),
            above = max(0.0, to.above + above * left),
        )
    }
}

/** How much of a catch-up is left: all of it as it starts, and none once its time is over. */
internal fun leftToCatchUp(ms: Long): Double {
    val left = 1 - (ms.toDouble() / CATCH_UP_MS).coerceIn(0.0, 1.0)
    return left * left
}

/**
 * The height that the map goes back to as a card closes: the one it opened at, so that the map is as
 * the card found it, or as near to that as the card's last height and the next sheet's come.
 *
 * @param from what the camera stood clear of as it closed.
 * @param covered how much the sheet under it covers.
 */
internal fun givenBack(
    openedAt: Double,
    from: Double,
    covered: Double,
): Double = openedAt.coerceIn(min(from, covered), max(from, covered))

/** A trip the camera took in whole, or the part of one that it went to. */
internal class FramedTrip(
    val box: MapBox,
    /** The sheet it was framed above. Nought where too little of the map was left. */
    val framedAbove: Double,
)

internal fun framedTrip(
    points: List<LngLat>,
    size: MapSize,
    above: Double,
): FramedTrip = FramedTrip(boxOf(points), if (size.tall - above >= TRIP_ROOM_DP) above else 0.0)

/**
 * The camera with all of a trip above a sheet. Over a sheet higher than [TRIP_FITTED_SHARE], or than
 * it was framed above, it keeps the size it has there and is only moved.
 *
 * @param now how the map is turned and tilted.
 */
internal fun cameraOn(
    trip: FramedTrip,
    size: MapSize,
    above: Double,
    now: MapCamera,
): SheetCamera {
    val sheet = min(above, max(trip.framedAbove, size.tall * TRIP_FITTED_SHARE))
    val margin = ((size.tall - sheet - LEAST_ROOM_DP) / 2).coerceIn(0.0, MARGIN_DP)
    val room = MapSize(size.wide - 2 * MARGIN_DP, size.tall - sheet - 2 * margin)
    val zoom = min(TRIP_ZOOM, trip.box.zoomIn(room, now.bearing))
    return SheetCamera(now.copy(middle = trip.box.middle, zoom = zoom), above)
}
