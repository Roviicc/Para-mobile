package ph.para.app

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.androidx.compose.koinViewModel
import ph.para.app.location.LocationState
import ph.para.app.location.LocationViewModel
import ph.para.app.map.BasemapState
import ph.para.app.map.BasemapViewModel
import ph.para.app.map.LitRoute
import ph.para.app.map.MapCamera
import ph.para.app.map.MapCameraViewModel
import ph.para.app.map.MapContents
import ph.para.app.map.ParaMap
import ph.para.app.map.litRoute
import ph.para.app.placeholder.PlaceholderLocation
import ph.para.app.placeholder.PlaceholderRoute
import ph.para.app.placeholder.PlaceholderRoutes
import ph.para.app.placeholder.PlaceholderScreen
import ph.para.app.published.MapState
import ph.para.app.published.PublishedMapViewModel
import ph.para.app.shell.Destination
import ph.para.app.shell.ShellViewModel
import ph.para.app.shell.onFullLine
import ph.para.shared.domain.busiestHotspot
import ph.para.shared.domain.compassWay
import ph.para.shared.domain.restingDirections
import ph.para.shared.model.Direction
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
    streets: BasemapViewModel = koinViewModel(),
) {
    val state by published.state.collectAsStateWithLifecycle()
    val camera by mapCamera.camera.collectAsStateWithLifecycle()
    val destination by shell.destination.collectAsStateWithLifecycle()
    val line by shell.line.collectAsStateWithLifecycle()
    val whereabouts by location.state.collectAsStateWithLifecycle()
    val isFollowing by location.isFollowing.collectAsStateWithLifecycle()
    val basemap by streets.state.collectAsStateWithLifecycle()
    val landmarks by streets.landmarks.collectAsStateWithLifecycle()
    // Here and not in the list, so that Back finds it where the commuter left it.
    val routesList = rememberLazyListState()
    val map = (state as? MapState.Ready)?.map
    val openRoute = (destination as? Destination.Route)?.directionId
    val openDirection = map?.directions?.find { it.id == openRoute }
    val contents =
        mapContents(map, onFullLine(openDirection, line))
            .copy(landmarks = landmarks, commuterAt = (whereabouts as? LocationState.At)?.point)

    LaunchedEffect(map) { map?.let { mapCamera.openAt(openingCamera(it)) } }
    LifecycleStartEffect(published) {
        published.refresh()
        onStopOrDispose {}
    }
    // With no map nothing is drawn over it, so there is nothing for Back to close.
    BackHandler(enabled = map != null && openRoute != null, onBack = shell::back)

    PlaceholderScreen(
        state = state,
        isBasemapMissing = basemap == BasemapState.Missing,
        onTryAgain = published::tryAgain,
        modifier = modifier,
        map = { mapModifier ->
            ParaMap(
                basemap = (basemap as? BasemapState.Ready)?.basemap,
                contents = contents,
                isFollowing = isFollowing,
                opensAt = camera,
                onCameraRest = mapCamera::onCameraRest,
                onMoveByHand = location::onMapMoveByHand,
                modifier = mapModifier,
            )
        },
        location = { WhereAmI(location) },
        open = { loaded, openModifier ->
            OpenDestination(destination, loaded, openDirection, shell, routesList, openModifier)
        },
    )
}

@Composable
private fun OpenDestination(
    destination: Destination,
    loaded: PublishedMap,
    openDirection: Direction?,
    shell: ShellViewModel,
    routesList: LazyListState,
    modifier: Modifier = Modifier,
) {
    val line by shell.line.collectAsStateWithLifecycle()
    // One branch for each destination. Ticket 05's screens take their places here.
    when (destination) {
        Destination.Routes -> {
            PlaceholderRoutes(
                directions = loaded.directions,
                listState = routesList,
                onRouteOpen = { shell.open(Destination.Route(it.id)) },
                modifier = modifier,
            )
        }

        is Destination.Route -> {
            PlaceholderRoute(
                direction = openDirection,
                line = line,
                onBack = shell::back,
                onTryAgain = shell::retryLine,
                modifier = modifier,
            )
        }
    }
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

/** Round the hotspot the most routes stop at, as the website opens. */
private fun openingCamera(map: PublishedMap): MapCamera =
    busiestHotspot(map.hotspots, map.links, map.directions)
        ?.let { MapCamera.closeTo(it.point) }
        ?: MapCamera.MetroManila

/** One way round of every route, as the lists show it. */
private fun restingOn(map: PublishedMap): List<Direction> {
    val way = compassWay(near = null)
    return restingDirections(map.directions) { direction, _ -> way(direction, map.directions) }
}

/** What of the published map to draw: the open route alone, or every route at rest. */
@Composable
private fun mapContents(
    map: PublishedMap?,
    open: Direction?,
): MapContents {
    val resting = remember(map) { map?.let(::restingOn).orEmpty() }
    val hotspots = map?.hotspots.orEmpty()
    val lit by produceState(emptyList<LitRoute>(), open, hotspots) {
        value =
            withContext(Dispatchers.Default) { listOfNotNull(open?.let { litRoute(it, hotspots) }) }
    }
    return MapContents(
        resting = if (open == null) resting else emptyList(),
        lit = lit,
        hotspots = hotspots,
    )
}
