package ph.para.app

import androidx.activity.compose.BackHandler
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
import ph.para.app.map.MapCameraViewModel
import ph.para.app.map.ParaMap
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

/** Joins the state holders to what is drawn. Everything under it only draws. */
@Composable
fun ParaApp(
    modifier: Modifier = Modifier,
    published: PublishedMapViewModel = koinViewModel(),
    mapCamera: MapCameraViewModel = koinViewModel(),
    shell: ShellViewModel = koinViewModel(),
) {
    val state by published.state.collectAsStateWithLifecycle()
    val camera by mapCamera.camera.collectAsStateWithLifecycle()
    val destination by shell.destination.collectAsStateWithLifecycle()
    val line by shell.line.collectAsStateWithLifecycle()
    var isBasemapMissing by remember { mutableStateOf(false) }
    val map = (state as? MapState.Ready)?.map

    LifecycleStartEffect(published) {
        published.refresh()
        onStopOrDispose {}
    }
    BackHandler(enabled = destination != Destination.Routes, onBack = shell::back)

    PlaceholderScreen(
        state = state,
        isBasemapMissing = isBasemapMissing,
        onTryAgain = published::tryAgain,
        modifier = modifier,
        map = { mapModifier ->
            ParaMap(
                routes = map?.directions.orEmpty(),
                lit = litLine(map, destination, line),
                opensAt = camera,
                onCameraRest = mapCamera::onCameraRest,
                onBasemapChange = { isLoaded -> isBasemapMissing = !isLoaded },
                modifier = mapModifier,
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
