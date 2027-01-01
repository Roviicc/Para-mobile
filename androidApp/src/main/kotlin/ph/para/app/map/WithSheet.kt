package ph.para.app.map

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.flow.filter
import org.maplibre.android.maps.MapView
import ph.para.app.design.LocalIsStill
import ph.para.shared.model.LngLat

/**
 * What takes the map along with the sheet in sight.
 *
 * @param commuterAt where the dot is, while the map is kept on it.
 */
@Composable
internal fun rememberSheetFollow(
    mapView: MapView,
    sheet: SheetOnMap?,
    commuterAt: () -> LngLat?,
): SheetFollow {
    val follow = remember(mapView) { SheetFollow(nowMs = SystemClock::uptimeMillis) }
    val isStill = LocalIsStill.current
    SideEffect {
        follow.inView.commuterAt = commuterAt
        follow.isStill = isStill
    }
    DisposableEffect(follow, sheet) {
        follow.show(sheet)
        // Told by the sheet itself: whoever waits for it to be seen to move is a frame late.
        sheet?.state?.onMove = follow::onSheet
        onDispose { sheet?.state?.onMove = {} }
    }
    return follow
}

/**
 * Goes on for as long as the map moves with the sheet.
 *
 * @param onRest the map came to rest with it.
 */
@Composable
internal fun WithSheet(
    camera: CameraWatch,
    follow: SheetFollow,
    onRest: (MapCamera) -> Unit,
) {
    val currentOnRest by rememberUpdatedState(onRest)
    LaunchedEffect(camera, follow) {
        snapshotFlow { follow.isMoving }.filter { it }.collect {
            camera.withSheet(true)
            while (follow.isMoving) withFrameNanos { follow.onFrame() }
            camera.withSheet(false)
            follow.map?.let { currentOnRest(it.camera()) }
        }
    }
}
