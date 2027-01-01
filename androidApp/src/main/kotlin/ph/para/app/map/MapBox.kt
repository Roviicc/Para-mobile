package ph.para.app.map

import ph.para.shared.model.LngLat
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sinh

private const val TILE_DP = 512.0
private const val TURN = 360.0

/** A box round some points, north up. It is measured in shares of the world, as the map draws it. */
internal class MapBox(
    private val west: Double,
    private val east: Double,
    private val north: Double,
    private val south: Double,
) {
    val middle: LngLat
        get() = LngLat(lng = (west + east) / 2 * TURN, lat = latitudeAt((north + south) / 2))

    /**
     * How close the map can come with all of the box in a room, on a level map.
     *
     * @param bearing how far the map is turned, in degrees.
     */
    fun zoomIn(
        room: MapSize,
        bearing: Double,
    ): Double {
        val turned = Math.toRadians(bearing)
        val (along, across) = abs(cos(turned)) to abs(sin(turned))
        val (wide, tall) = east - west to south - north
        val share =
            max(
                (wide * along + tall * across) / max(1.0, room.wide),
                (wide * across + tall * along) / max(1.0, room.tall),
            )
        return -log2(share * TILE_DP)
    }
}

internal fun boxOf(points: List<LngLat>): MapBox {
    val across = points.map { it.lng / TURN }
    val down = points.map(::mercator)
    return MapBox(across.min(), across.max(), north = down.min(), south = down.max())
}

/** The other way round from [mercator]. */
private fun latitudeAt(down: Double): Double = Math.toDegrees(atan(sinh(PI * (1 - 2 * down))))
