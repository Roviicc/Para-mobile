package ph.para.app.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ph.para.app.location.LocationViewModel
import ph.para.app.map.CameraGoal
import ph.para.app.map.Framing
import ph.para.app.map.MapCameraViewModel

/** Where the app takes the map: to the walk to a route near, and back once no card is open. */
@Composable
internal fun goalOf(
    opened: Opened,
    framing: Framing,
    camera: MapCameraViewModel,
    location: LocationViewModel,
): CameraGoal? {
    val goal by camera.goal.collectAsStateWithLifecycle()
    val follow by location.follow.collectAsStateWithLifecycle()
    LaunchedEffect(opened.isAnything) { if (!opened.isAnything) camera.closeCards() }
    LaunchedEffect(follow.isOnCommuter) { if (follow.isOnCommuter) camera.onFollowing() }
    LaunchedEffect(framing.asked) {
        // The map stays on what was framed when the commuter moves.
        if (framing.asked > 0) {
            location.letGo()
            camera.onTakenElsewhere()
        }
    }
    LaunchedEffect(goal) {
        when (goal) {
            null -> {
                return@LaunchedEffect
            }

            CameraGoal.Commuter -> {
                location.locate()
                camera.onTakenElsewhere()
            }

            // Kept on the commuter, the map would be pulled back to them.
            is CameraGoal.TakeIn, is CameraGoal.BackTo -> {
                location.letGo()
            }
        }
    }
    return goal
}
