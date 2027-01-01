package ph.para.app.map

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMap.OnCameraMoveStartedListener
import ph.para.app.locator.DotPlace
import ph.para.shared.model.LngLat
import kotlin.math.cos

/** What the map's camera does, for what moves with it. The one composable that owns the map has it. */
@Stable
internal class CameraWatch {
    private var map: MapLibreMap? = null

    /** Goes up as the camera moves, for whoever reads where something is on the screen. */
    private var moves by mutableIntStateOf(0)

    /** The same as [isMoving], for a composable. */
    var isMovingNow by mutableStateOf(false)
        private set

    /** What is not covered, in pixels, as it was when the map last rested or a finger took it. */
    var sight by mutableStateOf<Rect?>(null)
        private set
    private var sightNow: () -> Rect? = { null }
    private var onLook: () -> Unit = {}

    /** How often the commuter's dot was tapped. */
    var pokes by mutableIntStateOf(0)
        private set

    private val mutableView = MutableStateFlow<ChevronView?>(null)
    private val mutableIsMoving = MutableStateFlow(false)
    private val mutableTouches = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** What is in sight. Null until the map is there. */
    val view: StateFlow<ChevronView?> = mutableView.asStateFlow()
    val isMoving: StateFlow<Boolean> = mutableIsMoving.asStateFlow()

    /** A finger on the map, whether it moves it or not. */
    val touches: Flow<Unit> = mutableTouches.asSharedFlow()

    /**
     * @param sightNow in pixels, what is not covered as it is asked.
     * @param onLook it was found to be another part of the map, with the camera at rest.
     */
    fun watch(
        map: MapLibreMap,
        sightNow: () -> Rect,
        onLook: () -> Unit,
    ) {
        this.map = map
        this.sightNow = sightNow
        this.onLook = onLook
        map.addOnCameraMoveStartedListener { reason ->
            moving(true)
            if (reason == OnCameraMoveStartedListener.REASON_API_GESTURE) {
                sight = sightNow()
                onTouch()
            }
        }
        map.addOnCameraMoveListener { see(map) }
        map.addOnCameraIdleListener {
            moving(false)
            sight = sightNow()
            see(map)
        }
        see(map)
    }

    fun onTouch() {
        mutableTouches.tryEmit(Unit)
    }

    fun onPoke() {
        pokes++
    }

    /** Looks again at what is not covered, which a card may have changed with the map at rest. */
    fun look() {
        val now = sightNow()
        if (isMovingNow || now == sight) return
        sight = now
        onLook()
    }

    /** Whether two quick taps bring the map closer. On the dot they are two taps on it. */
    fun takesDoubleTaps(isTaking: Boolean) {
        map?.uiSettings?.isDoubleTapGesturesEnabled = isTaking
        map?.uiSettings?.isQuickZoomGesturesEnabled = isTaking
    }

    /** Where a place on the map is on the screen, and how the dot lies there. */
    fun placeOf(point: LngLat): DotPlace? {
        // Read for whoever draws it, who then draws it again when the map has moved.
        if (moves == 0) return null
        val map = map ?: return null
        val at = map.projection.toScreenLocation(LatLng(point.lat, point.lng))
        val position = map.cameraPosition
        return DotPlace(
            middle = Offset(at.x, at.y),
            scale = dotScaleAt(position.zoom),
            degrees = position.bearing.toFloat(),
            flat = cos(Math.toRadians(position.tilt)).toFloat(),
        )
    }

    /** Whether a tap is on the commuter's dot. */
    fun isOnDot(
        finger: Offset,
        commuterAt: LngLat?,
        dotRadiusPx: Float,
    ): Boolean {
        val dot = commuterAt?.let(::placeOf) ?: return false
        return (finger - dot.middle).getDistance() <= dotRadiusPx * dot.scale
    }

    private fun moving(isMoving: Boolean) {
        mutableIsMoving.value = isMoving
        isMovingNow = isMoving
    }

    private fun see(map: MapLibreMap) {
        moves++
        val bounds = map.projection.visibleRegion.latLngBounds
        mutableView.value =
            ChevronView(
                west = bounds.longitudeWest,
                south = bounds.latitudeSouth,
                east = bounds.longitudeEast,
                north = bounds.latitudeNorth,
                zoom = map.cameraPosition.zoom,
            )
    }
}

/** The dot is whole from street level in, and shrinks to this from there out. */
private const val WHOLE_FROM_ZOOM = 16.0
private const val SMALLEST_TO_ZOOM = 12.0
private const val SMALLEST = 0.54f

internal fun dotScaleAt(zoom: Double): Float {
    val share = (zoom - SMALLEST_TO_ZOOM) / (WHOLE_FROM_ZOOM - SMALLEST_TO_ZOOM)
    return SMALLEST + (1 - SMALLEST) * share.coerceIn(0.0, 1.0).toFloat()
}
