package ph.para.app.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ph.para.app.design.LocalIsStill
import ph.para.app.loader.MapLoader
import ph.para.app.location.LocationState
import ph.para.app.location.LocationViewModel
import ph.para.app.locator.Commuter
import ph.para.app.locator.Pick
import ph.para.app.map.BasemapState
import ph.para.app.map.BasemapViewModel
import ph.para.app.map.Framing
import ph.para.app.map.ListedLook
import ph.para.app.map.LitRoute
import ph.para.app.map.MapCamera
import ph.para.app.map.MapCameraViewModel
import ph.para.app.map.MapContents
import ph.para.app.map.MapRoom
import ph.para.app.map.ParaMap
import ph.para.app.map.SheetOnMap
import ph.para.app.map.litRoute
import ph.para.app.near.NearViewModel
import ph.para.app.published.MapState
import ph.para.app.published.TodaysFares
import ph.para.app.shell.Destination
import ph.para.app.trip.OpenTrip
import ph.para.app.trip.tripMarks
import ph.para.app.walk.WalkViewModel
import ph.para.app.walk.Walking
import ph.para.shared.domain.ModePick
import ph.para.shared.domain.busiestHotspot
import ph.para.shared.domain.compassWay
import ph.para.shared.domain.passesModePicks
import ph.para.shared.domain.restingDirections
import ph.para.shared.model.CommuterWhere
import ph.para.shared.model.Direction
import ph.para.shared.model.LngLat
import ph.para.shared.model.PublishedMap

/**
 * Joins the map to the state it draws.
 *
 * @param sheet what covers the map's foot, which takes the map along as it moves.
 * @param opened an open route is drawn alone, and a list's routes are lit over the rest.
 */
@Composable
internal fun MapPane(
    state: MapState,
    fares: TodaysFares?,
    opened: Opened,
    picks: Set<ModePick>,
    room: MapRoom,
    sheet: SheetOnMap?,
    streets: BasemapViewModel,
    camera: MapCameraViewModel,
    location: LocationViewModel,
    near: NearViewModel,
    walks: WalkViewModel,
    trip: OpenTrip?,
    framing: Framing,
    onTap: (List<Direction>) -> Unit,
    onAllDrawn: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val map = (state as? MapState.Ready)?.map
    val basemap by streets.state.collectAsStateWithLifecycle()
    val landmarks by streets.landmarks.collectAsStateWithLifecycle()
    val opensAt by camera.camera.collectAsStateWithLifecycle()
    val whereabouts by location.state.collectAsStateWithLifecycle()
    val follow by location.follow.collectAsStateWithLifecycle()
    val isFollowing = follow.isOnCommuter
    val heading = location.heading.collectAsStateWithLifecycle()
    val isStill = LocalIsStill.current
    SideEffect { location.onStillness(isStill) }
    LaunchedEffect(map, fares, picks) { near.show(map, fares, picks) }
    NearCommuter(near, whereabouts, isFollowing)
    FramePlace(opened, framing)
    val goal = goalOf(opened, framing, camera, location)
    LaunchedEffect(isFollowing) { if (isFollowing) framing.leave() }
    LaunchedEffect(map) { map?.let { camera.openAt(openingCamera(it)) } }
    ParaMap(
        basemap = (basemap as? BasemapState.Ready)?.basemap,
        contents =
            mapContents(map, opened.direction, opened.listed, picks)
                .copy(
                    landmarks = landmarks,
                    marks = tripMarks(trip),
                    markedTrip = trip?.direction?.id,
                ).framedBy(framing, trip, opened)
                .withCommuter(location, near, opened),
        room = room,
        sheet = sheet,
        walking = walkingTo(opened, map, walks, camera),
        following = follow,
        heading = { heading.value },
        goal = goal,
        onSetOut = camera::onSetOut,
        opensAt = opensAt,
        onDrawn = camera::onOpened,
        onCameraRest = { at, middleInSight ->
            // Arriving is no news either: the list is still the one of this place.
            val wasAway = camera.isAway
            camera.onCameraRest(at)
            if (!wasAway && middleInSight != null) near.onMapRest(middleInSight)
        },
        onMoveByHand = {
            location.letGo()
            camera.onTakenElsewhere()
            near.onMapMoveByHand()
            framing.leave()
        },
        onDotInSight = location::onDotInSight,
        // An open trip is alone on the map, so no tap there is on another route.
        onTap = { ids ->
            if (opened.direction == null) {
                onTap(map?.directions.orEmpty().filter { it.id in ids })
            }
        },
        onAllDrawn = onAllDrawn,
        modifier = modifier,
    )
    Loading(state, basemap, camera, room)
}

/** The routes near are those near the commuter, while the map is on them. */
@Composable
private fun NearCommuter(
    near: NearViewModel,
    whereabouts: LocationState,
    isFollowing: Boolean,
) {
    LaunchedEffect(whereabouts, isFollowing) {
        near.onCommuter(whereabouts.where()?.at, isFollowing)
    }
}

/** The walk to what is open, if that is a route from the routes near. */
@Composable
private fun walkingTo(
    opened: Opened,
    map: PublishedMap?,
    walks: WalkViewModel,
    camera: MapCameraViewModel,
): Walking {
    val walk by walks.walk.collectAsStateWithLifecycle()
    val isOnItsWay by camera.isOnItsWay.collectAsStateWithLifecycle()
    LaunchedEffect(opened.destination, opened.direction, map) {
        walks.show(isTrip = opened.destination is Destination.Route, opened.direction, map)
    }
    return Walking(walk, isOnItsWay, walks::onStreets)
}

@Composable
private fun Loading(
    state: MapState,
    basemap: BasemapState,
    camera: MapCameraViewModel,
    room: MapRoom,
) {
    val hasOpened by camera.hasOpened.collectAsStateWithLifecycle()
    LaunchedEffect(basemap) { if (basemap == BasemapState.Missing) camera.onOpened() }
    // With an answer that is no map, the message that says so takes the loader's place.
    val isOnItsWay = state is MapState.Ready && !hasOpened
    MapLoader(isLoading = state == MapState.Loading || isOnItsWay, room)
}

internal fun LocationState.where(): CommuterWhere? =
    (this as? LocationState.At)?.let { CommuterWhere(it.point, it.accuracyM.toDouble()) }

/** The commuter's dot, and all it goes by. */
@Composable
private fun MapContents.withCommuter(
    location: LocationViewModel,
    near: NearViewModel,
    opened: Opened,
): MapContents {
    val state by location.state.collectAsStateWithLifecycle()
    val asks by location.asks.collectAsStateWithLifecycle()
    val isFromMiddle by near.isFromMiddle.collectAsStateWithLifecycle()
    val commuter =
        remember(state, asks) {
            val speedMps = (state as? LocationState.At)?.speedMps ?: 0f
            state.where()?.let { Commuter(it, speedMps, asks) }
        }
    return copy(
        commuter = commuter,
        pick = opened.pick(),
        isFromMiddle = isFromMiddle,
        isCardOpen = opened.isAnything,
    )
}

/** What the commuter's dot looks at. A route's two ways round are one pick. */
@Composable
private fun Opened.pick(): Pick =
    remember(this) {
        val open = direction
        val hotspot = place?.hotspot
        when {
            hotspot != null -> {
                Pick(hotspot.id, listOf(listOf(hotspot.point)))
            }

            open != null -> {
                Pick(open.route.id, listOfNotNull(open.line?.points))
            }

            else -> {
                val routes = listed.map { it.route.id }.distinct().sorted()
                Pick(routes.joinToString().ifEmpty { null }, listed.mapNotNull { it.line?.points })
            }
        }
    }

/** Round the hotspot the most routes stop at, as the website opens. */
private fun openingCamera(map: PublishedMap): MapCamera =
    busiestHotspot(map.hotspots, map.links, map.directions)
        ?.let { MapCamera.closeTo(it.point) }
        ?: MapCamera.MetroManila

/** One way round of every route the filter keeps, as the lists show it. */
private fun restingOn(
    map: PublishedMap,
    picks: Set<ModePick>,
): List<Direction> =
    restingDirections(
        map.directions.filter { passesModePicks(it, picks) },
        compassWay(near = null),
    )

/** What of the published map to draw: the open route alone, or every route at rest. */
@Composable
private fun mapContents(
    map: PublishedMap?,
    open: Direction?,
    listed: List<Direction>,
    picks: Set<ModePick>,
): MapContents {
    val resting = remember(map, picks) { map?.let { restingOn(it, picks) }.orEmpty() }
    val hotspots = map?.hotspots.orEmpty()
    val lit by produceState(emptyList<LitRoute>(), open, listed, hotspots) {
        value =
            withContext(Dispatchers.Default) {
                if (open == null) {
                    listed.map { litRoute(it, hotspots, ListedLook) }
                } else {
                    listOf(litRoute(open, hotspots))
                }
            }
    }
    return MapContents(
        resting = if (open == null) resting else emptyList(),
        lit = lit,
        hotspots = hotspots,
    )
}
