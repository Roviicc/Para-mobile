package ph.para.app.screen

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
import androidx.compose.runtime.Composable
import ph.para.app.location.LocationViewModel

/** Both, so that Android 12 and newer let the commuter choose to say only roughly. */
private val LOCATION_PERMISSIONS =
    arrayOf(
        Manifest.permission.ACCESS_COARSE_LOCATION,
        Manifest.permission.ACCESS_FINE_LOCATION,
    )

/** "Where am I": shows the commuter, and asks their permission first when it has to. */
@Composable
internal fun rememberLocate(location: LocationViewModel): () -> Unit {
    val askPermission =
        rememberLauncherForActivityResult(RequestMultiplePermissions()) { answers ->
            // None when Android cut the question short: the commuter has not said no.
            if (answers.isNotEmpty()) location.onPermissionAnswer()
        }
    return { if (!location.locate()) askPermission.launch(LOCATION_PERMISSIONS) }
}
