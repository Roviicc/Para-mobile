package ph.para.app

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
import androidx.compose.foundation.lazy.rememberLazyListState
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
import ph.para.app.placeholder.PlaceholderRoutes
import ph.para.app.placeholder.PlaceholderScreen
import ph.para.app.published.MapState
import ph.para.app.published.PublishedMapViewModel
import ph.para.app.shell.Destination
import ph.para.app.shell.ShellViewModel
import ph.para.app.shell.litLine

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
    // Here and not in the list, so that Back finds it where the commuter left it.
    val routesList = rememberLazyListState()
    val map = (state as? MapState.Ready)?.map
    val openRoute = (destination as? Destination.Route)?.directionId
    val openDirection = map?.directions?.find { it.id == openRoute }

    LifecycleStartEffect(published) {
        published.refresh()
        onStopOrDispose {}
    }
    // With no map nothing is drawn over it, so there is nothing for Back to close.
    BackHandler(enabled = map != null && openRoute != null, onBack = shell::back)

    PlaceholderScreen(
        state = state,
        isBasemapMissing = isBasemapMissing,
        onTryAgain = published::tryAgain,
        modifier = modifier,
        map = { mapModifier ->
            ParaMap(
                routes = map?.directions.orEmpty(),
                commuterAt = (whereabouts as? LocationState.At)?.point,
                isFollowing = isFollowing,
                lit = litLine(openDirection, line),
                opensAt = camera,
                onCameraRest = mapCamera::onCameraRest,
                onMoveByHand = location::onMapMoveByHand,
                onBasemapChange = { isLoaded -> isBasemapMissing = !isLoaded },
                modifier = mapModifier,
            )
        },
        location = { WhereAmI(location) },
        open = { loaded, openModifier ->
            // One branch for each destination. Ticket 05's screens take their places here.
            when (destination) {
                Destination.Routes -> {
                    PlaceholderRoutes(
                        directions = loaded.directions,
                        listState = routesList,
                        onRouteOpen = { shell.open(Destination.Route(it.id)) },
                        modifier = openModifier,
                    )
                }

                is Destination.Route -> {
                    PlaceholderRoute(
                        direction = openDirection,
                        line = line,
                        onBack = shell::back,
                        onTryAgain = shell::retryLine,
                        modifier = openModifier,
                    )
                }
            }
        },
    )
}

@Composable
private fun WhereAmI(location: LocationViewModel) {
    val state by location.state.collectAsStateWithLifecycle()
    val askPermission =
        rememberLauncherForActivityResult(RequestMultiplePermissions()) { answers ->
            // None when Android cut the question short: the commuter has not said no.
            if (answers.isNotEmpty()) location.onPermissionAnswer()
        }
    PlaceholderLocation(
        state = state,
        onLocate = { if (!location.locate()) askPermission.launch(LOCATION_PERMISSIONS) },
    )
}
