package ph.para.app.map

import ph.para.shared.model.LngLat
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.pow
import kotlin.math.sinh

private const val TILE_DP = 512.0
private const val TURN = 360.0

/**
 * The points, or a box round their middle when they are so near to each other that bringing them
 * into sight would take the map closer than [zoom].
 *
 * @param wideDp and [tallDp] the room they are framed in.
 */
internal fun noCloserThan(
    zoom: Double,
    points: List<LngLat>,
    wideDp: Double,
    tallDp: Double,
): List<LngLat> {
    val worldDp = TILE_DP * 2.0.pow(zoom)
    val (wide, tall) = wideDp / worldDp to tallDp / worldDp
    val across = points.map { it.lng / TURN }
    val down = points.map { mercator(it) }
    if (across.max() - across.min() >= wide || down.max() - down.min() >= tall) return points
    val (x, y) = (across.max() + across.min()) / 2 to (down.max() + down.min()) / 2
    return listOf(-1, 1).map { side ->
        LngLat(lng = (x + side * wide / 2) * TURN, lat = latitudeAt(y + side * tall / 2))
    }
}

/** The other way round from [mercator]. */
private fun latitudeAt(down: Double): Double = Math.toDegrees(atan(sinh(PI * (1 - 2 * down))))
