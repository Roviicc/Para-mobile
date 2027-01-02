package ph.para.app.map

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.expressions.Expression.all
import org.maplibre.android.style.expressions.Expression.eq
import org.maplibre.android.style.expressions.Expression.get
import org.maplibre.android.style.expressions.Expression.gte
import org.maplibre.android.style.expressions.Expression.literal
import org.maplibre.android.style.expressions.Expression.zoom
import org.maplibre.android.style.sources.VectorSource
import org.maplibre.geojson.Feature
import ph.para.app.walk.Walking
import ph.para.shared.domain.STREET_ZOOM
import ph.para.shared.domain.streetTilesRound
import ph.para.shared.domain.walkedClasses
import kotlin.coroutines.resume
import kotlin.time.Duration.Companion.milliseconds

/** The layer of the basemap's tiles that holds its streets and footways. */
private const val STREETS = "transportation"

/**
 * The ways of one class, of the deepest tiles alone: those of other zooms, which the map keeps while
 * the deepest come in, leave out the footways. A tile drawn closer than it was made for says how
 * close, and so is in too.
 */
private fun streetsOf(wayClass: String): Expression =
    all(gte(zoom(), literal(STREET_ZOOM)), eq(get("class"), wayClass))

/**
 * The streets the map has loaded. MapLibre is asked on the main thread, as it insists. So it is for
 * one class of them at a time, and a slow phone has a frame between two.
 * A tile with nothing in it but motorways, trunk roads or rails so looks as if it were not in, and a
 * walk that starts there is the straight line.
 *
 * @return null when another style is on its way, as this one's sources are gone by then.
 */
private suspend fun Style.loadedStreets(): List<Feature>? {
    val streets = mutableListOf<Feature>()
    for (wayClass in walkedClasses) {
        if (!isFullyLoaded) return null
        getSourceAs<VectorSource>(TILES)
            ?.querySourceFeatures(arrayOf(STREETS), streetsOf(wayClass))
            ?.let(streets::addAll)
        withFrameNanos {}
    }
    return streets
}

/** The tiles the map waits for. Ask for them before it has a style. */
@Composable
internal fun rememberTilesOnTheirWay(mapView: MapView): TilesOnTheirWay {
    val onTheirWay = remember(mapView) { TilesOnTheirWay() }
    DisposableEffect(mapView, onTheirWay) {
        mapView.addOnTileActionListener(onTheirWay)
        onDispose { mapView.removeOnTileActionListener(onTheirWay) }
    }
    return onTheirWay
}

/** Draws the walk, and has it looked for along the streets. */
@Composable
internal fun WalkOnMap(
    mapView: MapView,
    style: Style,
    walking: Walking,
    camera: CameraWatch,
    onTheirWay: TilesOnTheirWay,
) {
    LaunchedEffect(style, walking.walk) { style.showWalk(walking.walk) }
    HandsOverStreets(mapView, style, walking, camera, onTheirWay)
}

/**
 * Hands over the streets the map has loaded, once it has come to rest with those round the walk in.
 * Once for each walk. They are the tiles the map shows, online or from the offline map, so nothing
 * is asked of any server for it.
 */
@Composable
private fun HandsOverStreets(
    mapView: MapView,
    style: Style,
    walking: Walking,
    camera: CameraWatch,
    onTheirWay: TilesOnTheirWay,
) {
    val currentOnStreets by rememberUpdatedState(walking.onStreets)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val isOnItsWay = walking.isOnItsWay
    val ends = walking.walk?.takeUnless { it.hasLooked }?.ends
    LaunchedEffect(mapView, style, ends, isOnItsWay) {
        if (ends == null || isOnItsWay) return@LaunchedEffect
        // MapLibre tells that the camera has set out only after it has.
        repeat(2) { withFrameNanos {} }
        val around = streetTilesRound(ends.start, ends.end)
        do {
            camera.isMoving.first { !it }
            mapView.drawnWith(lifecycle) { isWhole -> isWhole || !onTheirWay.isAnyOf(around) }
            // The walk is looked for again on the style that comes.
            val streets = style.loadedStreets() ?: return@LaunchedEffect
            val isStill = !camera.isMoving.value
            // What MapLibre gives is read off the main thread.
            if (isStill) currentOnStreets(ends) { streets.map(::wayOf) }
        } while (!isStill)
    }
}

/** How often a map at rest is asked for a frame, while its tiles come in. */
private val ASKS_EACH = 500.milliseconds

/**
 * Waits for a frame that will do. A map at rest draws none until it is asked, and none to tell that
 * a tile failed, so it is asked again and again.
 *
 * @param lifecycle no map is asked while the app is away.
 * @param isEnough whether it is, told if every tile the map has asked for is in it or has failed.
 */
private suspend fun MapView.drawnWith(
    lifecycle: Lifecycle,
    isEnough: (isWhole: Boolean) -> Boolean,
) {
    do {
        lifecycle.currentStateFlow.first { it.isAtLeast(Lifecycle.State.STARTED) }
    } while (withTimeoutOrNull(ASKS_EACH) { frameWith(isEnough) } == null)
}

private suspend fun MapView.frameWith(isEnough: (isWhole: Boolean) -> Boolean) =
    suspendCancellableCoroutine { waiting ->
        val onFrame =
            object : MapView.OnDidFinishRenderingFrameListener {
                override fun onDidFinishRenderingFrame(
                    fully: Boolean,
                    frameEncodingTime: Double,
                    frameRenderingTime: Double,
                ) {
                    if (!waiting.isActive || !isEnough(fully)) return
                    removeOnDidFinishRenderingFrameListener(this)
                    waiting.resume(Unit)
                }
            }
        addOnDidFinishRenderingFrameListener(onFrame)
        waiting.invokeOnCancellation { removeOnDidFinishRenderingFrameListener(onFrame) }
        getMapAsync { it.triggerRepaint() }
    }
