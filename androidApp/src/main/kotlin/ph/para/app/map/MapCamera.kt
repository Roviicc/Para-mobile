package ph.para.app.map

import ph.para.shared.model.LngLat

/**
 * What part of the map is in sight. Degrees, but for the zoom.
 *
 * @property roomPx how much of each side was left out as its middle was set. Null when not known.
 */
data class MapCamera(
    val middle: LngLat,
    val zoom: Double,
    val bearing: Double = 0.0,
    val tilt: Double = 0.0,
    val roomPx: List<Double>? = null,
) {
    /** Without the middle, which may be where the commuter is, so that no log carries it. */
    override fun toString(): String = "MapCamera(zoom=$zoom)"

    companion object {
        /** All of Metro Manila, on a phone held upright. */
        val MetroManila = MapCamera(LngLat(lng = 121.02, lat = 14.60), zoom = 10.5)

        /** About a kilometre round a place, as the website opens. */
        fun closeTo(place: LngLat): MapCamera = MapCamera(place, zoom = 12.8869)
    }
}
