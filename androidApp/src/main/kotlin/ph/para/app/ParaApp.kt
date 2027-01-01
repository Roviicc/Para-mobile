package ph.para.app

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.androidx.compose.koinViewModel
import ph.para.app.location.LocationState
import ph.para.app.location.LocationViewModel
import ph.para.app.map.MapCameraViewModel
import ph.para.app.map.ParaMap
import ph.para.app.placeholder.PlaceholderLocation
import ph.para.app.placeholder.PlaceholderRoute
import ph.para.app.placeholder.PlaceholderScreen
import ph.para.app.placeholder.placeholderRoutes
import ph.para.app.published.MapState
import ph.para.app.published.PublishedMapViewModel
import ph.para.app.shell.Destination
import ph.para.app.shell.LineState
import ph.para.app.shell.ShellViewModel
import ph.para.shared.model.Line
import ph.para.shared.model.PublishedMap

/** Both, so that Android 12 and newer let the commuter choose to say only roughly. */
private val LOCATION_PERMISSIONS =
    arrayOf(
        Manifest.permission.ACCESS_COARSE_LOCATION,
        Manifest.permission.ACCESS_FINE_LOCATION,
    )

/** Joins the state holders to what is drawn. Everything under it only draws. */
@Composable
fun ParaApp(
    modifier: Modifier = Modifier,
    published: PublishedMapViewModel = koinViewModel(),
    mapCamera: MapCameraViewModel = koinViewModel(),
    shell: ShellViewModel = koinViewModel(),
    location: LocationViewModel = koinViewModel(),
) {
    val state by published.state.collectAsStateWithLifecycle()
    val camera by mapCamera.camera.collectAsStateWithLifecycle()
    val destination by shell.destination.collectAsStateWithLifecycle()
    val line by shell.line.collectAsStateWithLifecycle()
    val whereabouts by location.state.collectAsStateWithLifecycle()
    val isFollowing by location.isFollowing.collectAsStateWithLifecycle()
    var isBasemapMissing by remember { mutableStateOf(false) }
    val map = (state as? MapState.Ready)?.map

    LifecycleStartEffect(published) {
        published.refresh()
        onStopOrDispose {}
    }
    BackHandler(enabled = destination != Destination.Routes, onBack = shell::back)

    val askPermission =
        rememberLauncherForActivityResult(RequestMultiplePermissions()) {
            location.onPermissionAnswer()
        }

    PlaceholderScreen(
        state = state,
        isBasemapMissing = isBasemapMissing,
        onTryAgain = published::tryAgain,
        modifier = modifier,
        map = { mapModifier ->
            ParaMap(
                routes = map?.directions.orEmpty(),
                lit = litLine(map, destination, line),
                commuterAt = (whereabouts as? LocationState.At)?.point,
                isFollowing = isFollowing,
                opensAt = camera,
                onCameraRest = mapCamera::onCameraRest,
                onMoveByHand = location::onMapMoveByHand,
                onBasemapChange = { isLoaded -> isBasemapMissing = !isLoaded },
                modifier = mapModifier,
            )
        },
        location = {
            PlaceholderLocation(
                state = whereabouts,
                onLocate = { if (!location.locate()) askPermission.launch(LOCATION_PERMISSIONS) },
            )
        },
        open = { loaded -> placeholderOf(destination, loaded, line, shell) },
    )
}

/** One branch for each destination. Ticket 05's screens take their places here. */
private fun LazyListScope.placeholderOf(
    destination: Destination,
    map: PublishedMap,
    line: LineState,
    shell: ShellViewModel,
) {
    when (destination) {
        Destination.Routes -> {
            placeholderRoutes(map.directions) { shell.open(Destination.Route(it.id)) }
        }

        is Destination.Route -> {
            item {
                PlaceholderRoute(
                    direction = map.directions.find { it.id == destination.directionId },
                    line = line,
                    onBack = shell::back,
                    onTryAgain = shell::retryLine,
                )
            }
        }
    }
}

/** The open route's full line once it is read, and its overview until then. */
private fun litLine(
    map: PublishedMap?,
    destination: Destination,
    line: LineState,
): Line? {
    if (destination !is Destination.Route) return null
    val direction = map?.directions?.find { it.id == destination.directionId }
    return (line as? LineState.Ready)?.line ?: direction?.line
}
