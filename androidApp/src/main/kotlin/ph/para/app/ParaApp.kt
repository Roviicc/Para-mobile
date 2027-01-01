package ph.para.app

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import ph.para.app.sheet.SheetRest
import ph.para.app.sheet.rememberSheetState
import ph.para.app.shell.Destination
import ph.para.app.shell.ShellViewModel
import ph.para.app.shell.onFullLine

/** How much of the map a list or a trip opens over, as on the website. */
private const val CARD_SHARE = 0.45f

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
) {
    val state by published.state.collectAsStateWithLifecycle()
    val destination by shell.destination.collectAsStateWithLifecycle()
    val line by shell.line.collectAsStateWithLifecycle()
    val picks by filter.picks.collectAsStateWithLifecycle()
    val map = (state as? MapState.Ready)?.map
    val openRoute = (destination as? Destination.Route)?.directionId
    val open = onFullLine(map?.directions?.find { it.id == openRoute }, line)
    val firstSheet = rememberSheetState(SheetRest.Full, hasTwoRests = true)
    val routeSheet = rememberSheetState(SheetRest.Share(CARD_SHARE))
    var isFiltering by rememberSaveable { mutableStateOf(false) }
    // Closed until the next time they ask where they are, which says it again.
    var isLocationNoteClosed by rememberSaveable { mutableStateOf(false) }
    val askWhere = rememberLocate(location)
    val locate = {
        isLocationNoteClosed = false
        askWhere()
    }

    LifecycleStartEffect(published) {
        published.refresh()
        onStopOrDispose {}
    }
    BackHandler(enabled = openRoute != null, onBack = shell::back)
    // After the one before, so that Back closes the filter first.
    BackHandler(enabled = isFiltering && map != null) { isFiltering = false }

    CommuterScreen(
        sheet = if (openRoute == null) firstSheet else routeSheet,
        credit = map?.attribution,
        modifier = modifier,
        map = { room -> MapPane(map, open, picks, room, streets, mapCamera, location) },
        controls = {
            val whereabouts by location.state.collectAsStateWithLifecycle()
            val isFollowing by location.isFollowing.collectAsStateWithLifecycle()
            // Nothing to narrow until the routes are in, or while one is open.
            val onFilter = { isFiltering = true }.takeIf { map != null && openRoute == null }
            MapControls(whereabouts, isFollowing, onLocate = locate, onFilter = onFilter)
        },
        notes = {
            Notes(state, streets, published::tryAgain)
            val whereabouts by location.state.collectAsStateWithLifecycle()
            val note = locationMessage(whereabouts) { isLocationNoteClosed = true }
            note?.takeIf { !isLocationNoteClosed }?.let { MessageCard(it) }
        },
        card = { isDocked ->
            OpenCard(destination, map, firstSheet, routeSheet, isDocked, shell, onLocate = locate)
        },
        over =
            if (isFiltering && map != null) {
                { isWide ->
                    FilterSheet(
                        picks = picks,
                        routeCount = routesLeft(map.directions, picks),
                        isWide = isWide,
                        onPicks = filter::pick,
                        onClose = { isFiltering = false },
                    )
                }
            } else {
                null
            },
    )
}

/** What the app has to say, at the top of the map. */
@Composable
private fun Notes(
    state: MapState,
    streets: BasemapViewModel,
    onTryAgain: () -> Unit,
) {
    val basemap by streets.state.collectAsStateWithLifecycle()
    mapMessage(state, basemap == BasemapState.Missing, onTryAgain)?.let { MessageCard(it) }
    NotRefreshedPill(state)
}
