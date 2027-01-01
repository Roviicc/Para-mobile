package ph.para.app.screen

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ph.para.app.location.LocationViewModel
import ph.para.app.notices.Message
import ph.para.app.notices.locationMessage

/** Both, so that Android 12 and newer let the commuter choose to say only roughly. */
private val LOCATION_PERMISSIONS =
    arrayOf(
        Manifest.permission.ACCESS_COARSE_LOCATION,
        Manifest.permission.ACCESS_FINE_LOCATION,
    )

/**
 * "Where am I".
 *
 * @property locate shows the commuter, and asks their permission first when it has to.
 * @property note why there is no dot, until they close it. Asking again says it again.
 */
internal class LocationAsk(
    val locate: () -> Unit,
    val note: Message?,
)

@Composable
internal fun rememberLocationAsk(location: LocationViewModel): LocationAsk {
    val state by location.state.collectAsStateWithLifecycle()
    var isClosed by rememberSaveable { mutableStateOf(false) }
    val askPermission =
        rememberLauncherForActivityResult(RequestMultiplePermissions()) { answers ->
            // None when Android cut the question short: the commuter has not said no.
            if (answers.isNotEmpty()) location.onPermissionAnswer()
        }
    return LocationAsk(
        locate = {
            isClosed = false
            if (!location.locate()) askPermission.launch(LOCATION_PERMISSIONS)
        },
        note = locationMessage(state, onClose = { isClosed = true }).takeIf { !isClosed },
    )
}
