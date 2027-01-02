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
    private var isWithSheet = false

    /** Goes up as the camera moves, for whoever reads where something is on the screen. */
    private var moves by mutableIntStateOf(0)

    /** Whether the commuter or the app moves it, and no sheet. */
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

    /** Whether anything moves it, a sheet too. */
    val isMoving: StateFlow<Boolean> = mutableIsMoving.asStateFlow()

    /** A finger on the map, whether it moves it or not. */
    val touches: Flow<Unit> = mutableTouches.asSharedFlow()

    /**
     * @param sightNow in pixels, what is not covered as it is asked.
     * @param isBySheet whether a sheet took the camera where it is. MapLibre tells of each of its
     *   moves only later, and they are seen as they are made.
     * @param onLook it was found to be another part of the map, with the camera at rest.
     */
    fun watch(
        map: MapLibreMap,
        sightNow: () -> Rect,
        isBySheet: () -> Boolean,
        onLook: () -> Unit,
    ) {
        this.map = map
        this.sightNow = sightNow
        this.onLook = onLook
        map.addOnCameraMoveStartedListener { reason ->
            val isByHand = reason == OnCameraMoveStartedListener.REASON_API_GESTURE
            if (isByHand || !isBySheet()) moving(true)
            if (isByHand) {
                sight = sightNow()
                onTouch()
            }
        }
        map.addOnCameraMoveListener { if (!isBySheet()) see() }
        map.addOnCameraIdleListener {
            moving(false)
            if (isBySheet()) return@addOnCameraIdleListener
            sight = sightNow()
            see()
        }
        see()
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

    /** Whether a place, or anything drawn within [aroundPx] of it, is on the screen. */
    fun isInSight(
        point: LngLat,
        aroundPx: Float,
    ): Boolean {
        val at = placeOf(point)?.middle ?: return false
        val map = map ?: return false
        return Rect(0f, 0f, map.width, map.height).inflate(aroundPx).contains(at)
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
        isMovingNow = isMoving
        mutableIsMoving.value = isMoving || isWithSheet
    }

    /** @param isMoving from the sheet's first move until the map has caught up with its rest. */
    fun withSheet(isMoving: Boolean) {
        isWithSheet = isMoving
        mutableIsMoving.value = isMoving || isMovingNow
    }

    /** The camera has moved: what is drawn over the map goes with it in this frame. */
    fun see() {
        val map = map ?: return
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
