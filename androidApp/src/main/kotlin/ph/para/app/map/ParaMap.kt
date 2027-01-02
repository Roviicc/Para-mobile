package ph.para.app.map

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.maplibre.android.maps.MapLibreMap.OnCameraMoveStartedListener
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import ph.para.app.R
import ph.para.app.design.LocalIsStill
import ph.para.app.locator.BEAM_LONG
import ph.para.app.locator.DOT_RADIUS
import ph.para.app.locator.GlidingDot
import ph.para.app.locator.rememberGlidingDot
import ph.para.shared.model.LngLat

/**
 * The map: Para's basemap with the routes on it. The only part of the app that touches MapLibre.
 *
 * It shows no credits of its own, as Para's style file carries none. Whoever places it shows them.
 *
 * @param basemap null until it has come. Nothing is drawn without it.
 * @param room how much of it is covered, for where the app moves it to.
 * @param sheet what covers its foot, which takes the map along as it moves. Null for none.
 * @param isFollowing keeps the camera on the commuter's dot.
 * @param heading which way the phone faces, in degrees clockwise from north. Null while it doesn't say.
 * @param goal where the app takes the map by itself. Null while it is left alone.
 * @param onSetOut the map is on its way to the goal.
 * @param opensAt where the map opens. Null while that is not known, and a later change moves nothing.
 * @param onDrawn the streets are on the map, with the app's layers.
 * @param onCameraRest the camera came to rest, moved by the commuter or not. The middle in sight is
 *   that of what is not covered now, which the camera may have been set for another card's height.
 *   Null when a sheet moved the map and what was in the middle still is.
 * @param onMoveByHand the commuter moved the map themselves, which the app's own moves never are.
 * @param onAllDrawn the streets in sight and the routes are both drawn. It may come again.
 * @param onDotInSight whether the commuter's dot, or the beam from it, is on the screen now.
 * @param onTap the directions at rest whose lines are under a finger. None where there is no line.
 */
@Composable
internal fun ParaMap(
    basemap: Basemap?,
    contents: MapContents,
    room: MapRoom,
    sheet: SheetOnMap?,
    isFollowing: Boolean,
    heading: () -> Float?,
    goal: CameraGoal?,
    onSetOut: (CameraGoal) -> Unit,
    opensAt: MapCamera?,
    onDrawn: () -> Unit,
    onCameraRest: (MapCamera, middleInSight: LngLat?) -> Unit,
    onMoveByHand: () -> Unit,
    onDotInSight: (Boolean) -> Unit,
    onTap: (directionIds: List<String>) -> Unit,
    onAllDrawn: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val description = stringResource(R.string.map_description)
    val mapView = rememberMapView()
    val camera = remember(mapView) { CameraWatch() }
    val commuterAt = contents.commuter?.where?.at
    val dot = rememberGlidingDot(commuterAt)
    val follow = rememberSheetFollow(mapView, sheet, commuterAt = { dot.at.takeIf { isFollowing } })
    val hasGhost = contents.isFromMiddle && !contents.isCardOpen
    var hasMoved by remember(mapView) { mutableStateOf(false) }
    // Until the map has opened, where it rests by itself is nobody's place.
    val onRest = { at: MapCamera, middle: LngLat? ->
        if (middle != null) {
            follow.inView.isUnread = false
            if (hasGhost) follow.inView.ghostAt = middle
        }
        if (opensAt != null || hasMoved) onCameraRest(at, middle)
    }
    Heard(
        mapView = mapView,
        camera = camera,
        opensAt = opensAt,
        room = room,
        dot = dot,
        follow = follow,
        onCameraRest = onRest,
        onMoveByHand = {
            hasMoved = true
            follow.onHand(hasMoved = true)
            onMoveByHand()
        },
        onTap = onTap,
    )
    SideEffect { follow.onRest = onRest }
    WithSheet(camera, follow)
    WatchedDot(camera, dot, onDotInSight)
    OpenedAt(mapView, opensAt, isElsewhere = hasMoved || isFollowing, room)
    val ghost = rememberGhostRound(contents)
    val style = rememberStyle(mapView, basemap)
    style?.let {
        TellsOnceDrawn(mapView, it, contents, onAllDrawn)
        Drawn(it, contents, dot, isSpent = ghost.isOut)
        PoppingMarks(it, contents.markedTrip)
        FlowingChevrons(it, contents.lit, camera)
    }
    LaunchedEffect(style) { if (style != null) onDrawn() }
    KeptOn(mapView, commuterAt.takeIf { isFollowing }, room, follow)
    Framed(mapView, contents, room, follow)
    StillWhole(mapView, opensAt, contents, room, follow)
    TakenTo(mapView, goal, room, follow, onSetOut)

    Box(modifier.tapsOnDot(camera, dot, onDown = { follow.onHand(hasMoved = false) })) {
        AndroidView(
            factory = { mapView },
            modifier = Modifier.fillMaxSize(),
            // On the view itself, in place of the words MapLibre gives it.
            update = { it.contentDescription = description },
        )
        OverTheMap(camera, contents, dot, ghost, follow, isFollowing, heading)
    }
}

/** Tells whether there is anything of the dot to see, as the map and the dot move. */
@Composable
private fun WatchedDot(
    camera: CameraWatch,
    dot: GlidingDot,
    onDotInSight: (Boolean) -> Unit,
) {
    val currentOnDotInSight by rememberUpdatedState(onDotInSight)
    val aroundPx = with(LocalDensity.current) { BEAM_LONG.toPx() }
    LaunchedEffect(camera, dot) {
        snapshotFlow { dot.at?.let { camera.isInSight(it, aroundPx) } == true }
            .collect { currentOnDotInSight(it) }
    }
}

/** Sets the map up once, and passes on what happens to it. */
@Composable
private fun Heard(
    mapView: MapView,
    camera: CameraWatch,
    opensAt: MapCamera?,
    room: MapRoom,
    dot: GlidingDot,
    follow: SheetFollow,
    onCameraRest: (MapCamera, middleInSight: LngLat) -> Unit,
    onMoveByHand: () -> Unit,
    onTap: (directionIds: List<String>) -> Unit,
) {
    val currentOnCameraRest by rememberUpdatedState(onCameraRest)
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnMoveByHand by rememberUpdatedState(onMoveByHand)
    val currentRoom by rememberUpdatedState(room)
    val density = LocalDensity.current
    LaunchedEffect(mapView) {
        mapView.getMapAsync { map ->
            map.cameraPosition =
                (opensAt ?: MapCamera.MetroManila).toCameraPosition(currentRoom.toPixels(density))
            val onRest = {
                val middle = map.middleOf(currentRoom.toPixels(density))
                currentOnCameraRest(map.camera(), middle)
            }
            val bySheet = MovedBySheet(map, density, camera) { currentRoom }
            map.addOnCameraIdleListener { if (!bySheet.isWhereLeft()) onRest() }
            map.addOnCameraMoveStartedListener { reason ->
                if (reason == OnCameraMoveStartedListener.REASON_API_GESTURE) currentOnMoveByHand()
            }
            val sightNow = { map.sightIn(currentRoom.toPixels(density)) }
            camera.watch(map, sightNow, bySheet::isWhereLeft, onLook = onRest)
            follow.map = bySheet
            follow.onSheet()
            map.addOnMapClickListener { place ->
                camera.onTouch()
                val finger = map.projection.toScreenLocation(place)
                val radiusPx = with(density) { DOT_RADIUS.toPx() }
                // The dot has taken that one already.
                if (!camera.isOnDot(Offset(finger.x, finger.y), dot.at, radiusPx)) {
                    currentOnTap(map.routesUnder(finger, density.density))
                }
                true
            }
            // The credits are words on the screen: the style has none for this button to show.
            map.uiSettings.isAttributionEnabled = false
            map.uiSettings.isLogoEnabled = false
        }
    }
}

/**
 * Opens the map at its place once that is known.
 *
 * @param isElsewhere a commuter who moved the map, or is being followed, before then stays there.
 */
@Composable
private fun OpenedAt(
    mapView: MapView,
    camera: MapCamera?,
    isElsewhere: Boolean,
    room: MapRoom,
) {
    val density = LocalDensity.current
    // As it is once the map is there: on a phone just turned, no card is measured before that.
    val currentRoom by rememberUpdatedState(room)
    LaunchedEffect(mapView, camera != null) {
        if (camera == null || isElsewhere) return@LaunchedEffect
        mapView.getMapAsync {
            it.cameraPosition = camera.toCameraPosition(currentRoom.toPixels(density))
        }
    }
}

/** The style on the map with the app's layers in it, or null until the map has drawn it. */
@Composable
private fun rememberStyle(
    mapView: MapView,
    basemap: Basemap?,
): Style? {
    var style by remember(mapView) { mutableStateOf<Style?>(null) }
    LaunchedEffect(mapView, basemap) {
        if (basemap == null) return@LaunchedEffect
        // The layers go with the style they were on.
        style = null
        val builder = Style.Builder().fromJson(basemap.style)
        basemap.pictures.forEach { (name, picture) -> builder.withImage(name, picture) }
        mapView.getMapAsync { map ->
            map.setStyle(builder) { loaded ->
                loaded.addHotspotLayers()
                loaded.addRouteLayers()
                loaded.addHotspotNames()
                loaded.addTripMarkLayers()
                loaded.addCommuterLayer()
                style = loaded
            }
        }
    }
    return style
}

/**
 * The library says of each frame whether all that is in sight was in it. That is true of the streets
 * alone too, and with streets that failed left out. So it counts from when the library has taken the
 * routes in, and with no tile missing.
 */
@Composable
private fun TellsOnceDrawn(
    mapView: MapView,
    style: Style,
    contents: MapContents,
    onAllDrawn: () -> Unit,
) {
    val currentOnAllDrawn by rememberUpdatedState(onAllDrawn)
    // An open trip is alone on the map.
    val source =
        when {
            contents.resting.isNotEmpty() -> ROUTES
            contents.lit.isNotEmpty() -> LIT
            else -> null
        }
    // From before the routes are in, as the streets' tiles may fail first.
    val missing = remember(mapView) { MissingTiles() }
    DisposableEffect(mapView, missing) {
        mapView.addOnTileActionListener(missing)
        onDispose { mapView.removeOnTileActionListener(missing) }
    }
    DisposableEffect(mapView, style, source) {
        var hasRoutes = false
        val onSource =
            MapView.OnSourceChangedListener { changed ->
                if (changed == source) hasRoutes = true
            }
        val onFrame =
            MapView.OnDidFinishRenderingFrameListener { isWhole, _, _ ->
                if (isWhole && hasRoutes && !missing.isAny) currentOnAllDrawn()
            }
        mapView.addOnSourceChangedListener(onSource)
        mapView.addOnDidFinishRenderingFrameListener(onFrame)
        onDispose {
            mapView.removeOnSourceChangedListener(onSource)
            mapView.removeOnDidFinishRenderingFrameListener(onFrame)
        }
    }
}

/** Keeps the app's layers showing what they should. */
@Composable
private fun Drawn(
    style: Style,
    contents: MapContents,
    dot: GlidingDot,
    isSpent: Boolean,
) {
    LaunchedEffect(style, contents.resting) {
        style.showRoutes(withContext(Dispatchers.Default) { routeFeatures(contents.resting) })
    }
    LaunchedEffect(style, contents.hotspots) {
        val (boxes, names) =
            withContext(Dispatchers.Default) {
                hotspotBoxes(contents.hotspots) to hotspotNames(contents.hotspots)
            }
        style.showHotspots(boxes, names)
    }
    LaunchedEffect(style, contents.landmarks) { style.showLandmarks(contents.landmarks) }
    LaunchedEffect(style, contents.lit) { style.showLit(contents.lit) }
    LaunchedEffect(style, contents.marks) { style.showTripMarks(contents.marks) }
    LaunchedEffect(style, contents.commuter?.where, isSpent) {
        style.showCommuter(contents.commuter?.where, isSpent)
    }
    // The map draws the circle and the app the dot over it, so the circle is told where that is.
    LaunchedEffect(style, dot) { snapshotFlow { dot.at }.collect(style::showCommuterAt) }
}

/** Keeps the camera on the commuter's dot, from fix to fix. Null while it is left alone. */
@Composable
private fun KeptOn(
    mapView: MapView,
    commuterAt: LngLat?,
    room: MapRoom,
    follow: SheetFollow,
) {
    val density = LocalDensity.current
    val isStill = LocalIsStill.current
    // The room it last went to them in. Null while it is elsewhere.
    var wentIn by remember(mapView) { mutableStateOf<MapRoom?>(null) }
    // How close, chosen once as it sets out: a fix on the way would find the map only partly there.
    var zoom by remember(mapView) { mutableStateOf<Double?>(null) }
    // Again as another card covers more of the map, so that it never hides the dot, and once a
    // sheet rests, for what a finger on the map or a fix on the way left to do.
    LaunchedEffect(mapView, commuterAt, room, follow.isMoving) {
        val isOnWay = wentIn != null
        if (commuterAt == null) {
            wentIn = null
            zoom = null
            return@LaunchedEffect
        }
        if (isOnWay && follow.isMoving && !isStill) {
            // The sheet has the map on the dot, wherever that glides. One that jumped is caught up with.
            follow.isLate = true
            wentIn = room
            return@LaunchedEffect
        }
        val ms = if (wentIn == room) FOLLOW_MS else TO_COMMUTER_MS
        mapView.getMapAsync {
            val kept = zoom ?: it.zoomToCommuter().also { chosen -> zoom = chosen }
            val roomPx = room.toPixels(density)
            val isThere = !follow.isAppMoving && it.isOn(commuterAt, kept, roomPx)
            if (isOnWay && isThere) return@getMapAsync
            // A sheet may take over from it, but not from the flight that was asked for, which a fix
            // on the way only turns.
            val onEnd = follow.onAppMove(isFlight = !isOnWay || follow.isInFlight)
            it.goTo(commuterAt, kept, roomPx, if (isStill) 0 else ms, onEnd)
        }
        wentIn = room
    }
}

/** Brings into sight whole what is asked for: a route, or a place. */
@Composable
private fun Framed(
    mapView: MapView,
    contents: MapContents,
    room: MapRoom,
    follow: SheetFollow,
) {
    val density = LocalDensity.current
    val isStill = LocalIsStill.current
    LaunchedEffect(mapView, contents.framed, contents.frame.isEmpty()) {
        if (contents.framed == 0 || contents.frame.size < 2) return@LaunchedEffect
        mapView.getMapAsync {
            if (contents.isFrameFlownTo) {
                it.flyTo(contents.frame, room, density, follow, isStill)
            } else {
                it.takeIn(contents.frame, room, density, follow, isStill)
            }
        }
    }
}

/** A phone that is turned has the trip whole as before, and its sheet is to go on keeping it so. */
@Composable
private fun StillWhole(
    mapView: MapView,
    opensAt: MapCamera?,
    contents: MapContents,
    room: MapRoom,
    follow: SheetFollow,
) {
    val density = LocalDensity.current
    // An app that Android closed meanwhile opens its map elsewhere.
    val hasCamera = remember(mapView) { opensAt != null }
    val isKept =
        hasCamera && contents.isFrameWhole && contents.framed == 0 && !contents.isFrameFlownTo
    LaunchedEffect(mapView, isKept, contents.frame) {
        if (!isKept || contents.frame.size < 2) return@LaunchedEffect
        mapView.getMapAsync {
            val above = room.bottom.value.toDouble()
            follow.inView.trip = framedTrip(contents.frame, it.sizeIn(room, density), above)
        }
    }
}

/** Takes the map to a goal, once. */
@Composable
private fun TakenTo(
    mapView: MapView,
    goal: CameraGoal?,
    room: MapRoom,
    follow: SheetFollow,
    onSetOut: (CameraGoal) -> Unit,
) {
    val density = LocalDensity.current
    val isStill = LocalIsStill.current
    val currentRoom by rememberUpdatedState(room)
    LaunchedEffect(mapView, goal) {
        if (goal == null) return@LaunchedEffect
        // Until the card it came with is measured, which says how much of the map is covered.
        repeat(2) { withFrameNanos {} }
        mapView.getMapAsync { it.goTo(goal, currentRoom, density, follow, isStill) }
        onSetOut(goal)
    }
}
