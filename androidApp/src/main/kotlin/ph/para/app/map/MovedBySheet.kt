package ph.para.app.map

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.maps.MapLibreMap
import ph.para.shared.model.LngLat

/**
 * MapLibre's map, as a sheet moves it: with the camera's padding, which keeps what is looked at the
 * same size on a tilted map, where a pan would not.
 *
 * @param room what the app's bars cover, whatever the sheet does.
 */
internal class MovedBySheet(
    private val map: MapLibreMap,
    private val density: Density,
    private val watch: CameraWatch,
    private val room: () -> MapRoom,
) : SheetsMap {
    private var leftAt: CameraPosition? = null

    /** What was asked for then, which the map gives back a little rounded. */
    private var asked: CameraPosition? = null

    override val size: MapSize
        get() = map.sizeIn(room(), density)

    override fun camera(): MapCamera = map.camera()

    override fun roomBelow(): Double {
        val belowPx = map.cameraPosition.padding?.last() ?: 0.0
        return belowPx / density.density
    }

    override fun middleAbove(above: Double): LngLat = map.middleOf(roomAbove(above))

    override fun moveTo(camera: SheetCamera) {
        val there = camera.camera.toCameraPosition(roomAbove(camera.above))
        // Held still, it is where it was, and the map has nothing to draw again.
        if (isWhereLeft() && there == asked) return
        asked = there
        map.moveCamera(CameraUpdateFactory.newCameraPosition(there))
        leftAt = map.cameraPosition
        watch.see()
    }

    override fun leave() {
        leftAt = null
    }

    /** Whether the camera is where a sheet last took it, and nothing else has moved it since. */
    fun isWhereLeft(): Boolean = leftAt != null && leftAt == map.cameraPosition

    private fun roomAbove(above: Double): DoubleArray =
        room().copy(bottom = above.dp).toPixels(density)
}
