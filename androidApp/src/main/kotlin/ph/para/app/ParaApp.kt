package ph.para.app

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.androidx.compose.koinViewModel
import ph.para.app.controls.MapControls
import ph.para.app.filter.FilterSheet
import ph.para.app.filter.FilterViewModel
import ph.para.app.filter.routesLeft
import ph.para.app.location.LocationViewModel
import ph.para.app.map.BasemapState
import ph.para.app.map.BasemapViewModel
import ph.para.app.map.MapCameraViewModel
import ph.para.app.near.NearViewModel
import ph.para.app.notices.MessageCard
import ph.para.app.notices.NotRefreshedPill
import ph.para.app.notices.locationMessage
import ph.para.app.notices.mapMessage
import ph.para.app.published.MapState
import ph.para.app.published.PublishedMapViewModel
import ph.para.app.screen.CommuterScreen
import ph.para.app.screen.MapPane
import ph.para.app.screen.OpenCard
import ph.para.app.screen.rememberLocate
import ph.para.app.screen.rememberOpened
import ph.para.app.screen.rememberSheets
import ph.para.app.screen.shownFor
import ph.para.app.shell.ShellViewModel

/** Joins the state holders to what is drawn. Everything under it only draws. */
@Composable
fun ParaApp(
    modifier: Modifier = Modifier,
    published: PublishedMapViewModel = koinViewModel(),
    mapCamera: MapCameraViewModel = koinViewModel(),
    shell: ShellViewModel = koinViewModel(),
    location: LocationViewModel = koinViewModel(),
    streets: BasemapViewModel = koinViewModel(),
    filter: FilterViewModel = koinViewModel(),
    nearby: NearViewModel = koinViewModel(),
) {
    val state by published.state.collectAsStateWithLifecycle()
    val picks by filter.picks.collectAsStateWithLifecycle()
    val map = (state as? MapState.Ready)?.map
    val opened = rememberOpened(shell, map)
    val near by nearby.near.collectAsStateWithLifecycle()
    val sheets = rememberSheets()
    var isFiltering by rememberSaveable { mutableStateOf(false) }
    val locate = rememberLocate(location)

    LifecycleStartEffect(published) {
        published.refresh()
        onStopOrDispose {}
    }
    BackHandler(enabled = opened.isAnything, onBack = shell::back)
    // After the one before, so that Back closes the filter first.
    BackHandler(enabled = isFiltering) { isFiltering = false }

    CommuterScreen(
        sheet = sheets.shownFor(opened.destination, near),
        modifier = modifier,
        map = { room ->
            MapPane(
                map = map,
                opened = opened,
                picks = picks,
                room = room,
                streets = streets,
                camera = mapCamera,
                location = location,
                near = nearby,
                onTap = shell::openTapped,
            )
        },
        controls = {
            val whereabouts by location.state.collectAsStateWithLifecycle()
            val isFollowing by location.isFollowing.collectAsStateWithLifecycle()
            // Nothing to narrow until the routes are in, or while a card is open.
            val onFilter =
                { isFiltering = true }.takeIf {
                    map != null && !opened.isAnything
                }
            MapControls(whereabouts, isFollowing, onLocate = locate, onFilter = onFilter)
        },
        notes = { Notes(state, streets, location, published::tryAgain) },
        card = { isDocked ->
            OpenCard(opened, near, sheets, isDocked, shell, onLocate = locate)
        },
        over = { isWide ->
            if (isFiltering && map != null) {
                FilterSheet(
                    picks = picks,
                    routeCount = routesLeft(map.directions, picks),
                    isWide = isWide,
                    onPicks = filter::pick,
                    onClose = { isFiltering = false },
                )
            }
        },
    )
}

/** What the app has to say, at the top of the map. */
@Composable
private fun Notes(
    state: MapState,
    streets: BasemapViewModel,
    location: LocationViewModel,
    onTryAgain: () -> Unit,
) {
    val basemap by streets.state.collectAsStateWithLifecycle()
    val whereabouts by location.state.collectAsStateWithLifecycle()
    // Closed until the next thing there is to say.
    var isClosed by remember(whereabouts::class) { mutableStateOf(false) }
    mapMessage(state, basemap == BasemapState.Missing, onTryAgain)?.let { MessageCard(it) }
    locationMessage(whereabouts) { isClosed = true }?.takeIf { !isClosed }?.let { MessageCard(it) }
    NotRefreshedPill(state)
}
