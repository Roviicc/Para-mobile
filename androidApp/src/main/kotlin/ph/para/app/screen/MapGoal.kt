package ph.para.app.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ph.para.app.location.LocationViewModel
import ph.para.app.map.CameraGoal
import ph.para.app.map.MapCameraViewModel

/** Where the app takes the map: to the walk to a route near, and back once no card is open. */
@Composable
internal fun goalOf(
    opened: Opened,
    camera: MapCameraViewModel,
    location: LocationViewModel,
): CameraGoal? {
    val goal by camera.goal.collectAsStateWithLifecycle()
    // The map is no longer kept on the commuter, so that it can go to the walk.
    LaunchedEffect(goal) { if (goal is CameraGoal.TakeIn) location.letGo() }
    LaunchedEffect(opened.isAnything) {
        if (!opened.isAnything && camera.closeCards()) location.locate()
    }
    return goal
}
