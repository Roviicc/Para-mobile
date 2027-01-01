package ph.para.app.map

import androidx.compose.ui.geometry.Offset
import ph.para.shared.model.LngLat
import kotlin.math.PI
import kotlin.math.asinh
import kotlin.math.atan
import kotlin.math.pow
import kotlin.math.sinh
import kotlin.math.tan

/** A level map, north up, that is where it is told to be. It works out its places by itself. */
internal class LevelMap(
    private var now: MapCamera,
    private var padding: Double,
    override val size: MapSize = MapSize(wide = 400.0, tall = 800.0),
) : SheetsMap {
    /** How many times a sheet moved it. */
    var moves = 0
        private set

    override fun camera() = now

    override fun roomBelow() = padding

    override fun middleAbove(above: Double): LngLat {
        val world = worldDp()
        val down = downOf(now.middle) * world + (middleY(above) - middleY(padding))
        return LngLat(now.middle.lng, Math.toDegrees(atan(sinh(PI * (1 - 2 * down / world)))))
    }

    override fun moveTo(camera: SheetCamera) {
        now = camera.camera
        padding = camera.above
        moves++
    }

    override fun leave() = Unit

    /** A finger or a flight takes it somewhere, clear of so much of a sheet. */
    fun put(
        camera: MapCamera,
        above: Double,
    ) {
        now = camera
        padding = above
    }

    /** Where a place is on the screen, in dp from the map's top left. */
    fun screenOf(point: LngLat): Offset {
        val world = worldDp()
        val x = (point.lng - now.middle.lng) / 360 * world + size.wide / 2
        val y = (downOf(point) - downOf(now.middle)) * world + middleY(padding)
        return Offset(x.toFloat(), y.toFloat())
    }

    private fun middleY(above: Double) = (size.tall - above) / 2

    private fun worldDp() = 512 * 2.0.pow(now.zoom)

    private fun downOf(point: LngLat) = (1 - asinh(tan(Math.toRadians(point.lat))) / PI) / 2
}
