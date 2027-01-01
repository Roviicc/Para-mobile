package ph.para.app.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ph.para.app.location.LocationState
import ph.para.app.location.LocationViewModel
import ph.para.app.map.BasemapState
import ph.para.app.map.BasemapViewModel
import ph.para.app.map.LitRoute
import ph.para.app.map.MapCamera
import ph.para.app.map.MapCameraViewModel
import ph.para.app.map.MapContents
import ph.para.app.map.MapRoom
import ph.para.app.map.ParaMap
import ph.para.app.map.litRoute
import ph.para.shared.domain.ModePick
import ph.para.shared.domain.busiestHotspot
import ph.para.shared.domain.compassWay
import ph.para.shared.domain.passesModePicks
import ph.para.shared.domain.restingDirections
import ph.para.shared.model.CommuterWhere
import ph.para.shared.model.Direction
import ph.para.shared.model.PublishedMap

/**
 * Joins the map to the state it draws.
 *
 * @param open the direction that is open, on its full line once that is read. Null draws them all.
 */
@Composable
internal fun MapPane(
    map: PublishedMap?,
    open: Direction?,
    picks: Set<ModePick>,
    room: MapRoom,
    streets: BasemapViewModel,
    camera: MapCameraViewModel,
    location: LocationViewModel,
    modifier: Modifier = Modifier,
) {
    val basemap by streets.state.collectAsStateWithLifecycle()
    val landmarks by streets.landmarks.collectAsStateWithLifecycle()
    val opensAt by camera.camera.collectAsStateWithLifecycle()
    val whereabouts by location.state.collectAsStateWithLifecycle()
    val isFollowing by location.isFollowing.collectAsStateWithLifecycle()
    LaunchedEffect(map) { map?.let { camera.openAt(openingCamera(it)) } }
    ParaMap(
        basemap = (basemap as? BasemapState.Ready)?.basemap,
        contents =
            mapContents(map, open, picks)
                .copy(landmarks = landmarks, commuter = whereabouts.where()),
        room = room,
        isFollowing = isFollowing,
        opensAt = opensAt,
        onCameraRest = camera::onCameraRest,
        onMoveByHand = location::onMapMoveByHand,
        modifier = modifier,
    )
}

internal fun LocationState.where(): CommuterWhere? =
    (this as? LocationState.At)?.let { CommuterWhere(it.point, it.accuracyM.toDouble()) }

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
    picks: Set<ModePick>,
): MapContents {
    val resting = remember(map, picks) { map?.let { restingOn(it, picks) }.orEmpty() }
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
