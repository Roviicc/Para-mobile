package ph.para.app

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
import ph.para.app.placeholder.PlaceholderScreen
import ph.para.app.published.MapState
import ph.para.app.published.PublishedMapViewModel

/** Joins the state holders to what is drawn. Everything under it only draws. */
@Composable
fun ParaApp(
    modifier: Modifier = Modifier,
    published: PublishedMapViewModel = koinViewModel(),
    mapCamera: MapCameraViewModel = koinViewModel(),
) {
    val state by published.state.collectAsStateWithLifecycle()
    val camera by mapCamera.camera.collectAsStateWithLifecycle()
    var isBasemapMissing by remember { mutableStateOf(false) }

    LifecycleStartEffect(published) {
        published.refresh()
        onStopOrDispose {}
    }

    PlaceholderScreen(
        state = state,
        isBasemapMissing = isBasemapMissing,
        onTryAgain = published::tryAgain,
        modifier = modifier,
    ) { mapModifier ->
        ParaMap(
            routes = (state as? MapState.Ready)?.map?.directions.orEmpty(),
            opensAt = camera,
            onCameraRest = mapCamera::onCameraRest,
            onBasemapChange = { isLoaded -> isBasemapMissing = !isLoaded },
            modifier = mapModifier,
        )
    }
}
