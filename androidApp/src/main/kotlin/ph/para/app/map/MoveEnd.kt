package ph.para.app.map

import org.maplibre.android.maps.MapLibreMap

/** Told alike of a move that got there and of one that was given up. */
internal class MoveEnd(
    private val onEnd: () -> Unit,
) : MapLibreMap.CancelableCallback {
    override fun onCancel() = onEnd()

    override fun onFinish() = onEnd()
}
