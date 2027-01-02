package ph.para.app

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject
import ph.para.app.controls.MapControls
import ph.para.app.controls.locateLook
import ph.para.app.design.ParaMotion
import ph.para.app.design.PillButton
import ph.para.app.design.RoundIconButton
import ph.para.app.filter.FilterViewModel
import ph.para.app.location.LocationViewModel
import ph.para.app.map.BasemapState
import ph.para.app.map.BasemapViewModel
import ph.para.app.map.MapCameraViewModel
import ph.para.app.map.SheetOnMap
import ph.para.app.map.rememberFraming
import ph.para.app.near.NearViewModel
import ph.para.app.notices.MapCredits
import ph.para.app.notices.Message
import ph.para.app.notices.NotRefreshedPill
import ph.para.app.notices.SlidingMessage
import ph.para.app.notices.mapMessage
import ph.para.app.notices.tooOldMessage
import ph.para.app.offline.rememberFinishedNote
import ph.para.app.published.FaresViewModel
import ph.para.app.published.MapState
import ph.para.app.published.PublishedMapViewModel
import ph.para.app.screen.Cards
import ph.para.app.screen.CommuterScreen
import ph.para.app.screen.LocationAsk
import ph.para.app.screen.MapPane
import ph.para.app.screen.Opened
import ph.para.app.screen.Over
import ph.para.app.screen.OverCard
import ph.para.app.screen.glidingTo
import ph.para.app.screen.rememberBehind
import ph.para.app.screen.rememberCover
import ph.para.app.screen.rememberLocationAsk
import ph.para.app.screen.rememberOpened
import ph.para.app.screen.rememberSheets
import ph.para.app.screen.shownFor
import ph.para.app.screen.where
import ph.para.app.search.SearchViewModel
import ph.para.app.sheet.SheetState
import ph.para.app.shell.LineState
import ph.para.app.shell.ShellViewModel
import ph.para.app.trip.rememberTrip
import ph.para.app.usage.CardWatch
import ph.para.app.usage.MapLoadWatch
import ph.para.shared.domain.ModePick
import ph.para.shared.domain.NearWay
import ph.para.shared.model.PublishedMap

/** Joins the state holders to what is drawn. Everything under it only draws. */
@Composable
fun ParaApp(
    modifier: Modifier = Modifier,
    published: PublishedMapViewModel = koinViewModel(),
    priced: FaresViewModel = koinViewModel(),
    mapCamera: MapCameraViewModel = koinViewModel(),
    shell: ShellViewModel = koinViewModel(),
    location: LocationViewModel = koinViewModel(),
    streets: BasemapViewModel = koinViewModel(),
    filter: FilterViewModel = koinViewModel(),
    nearby: NearViewModel = koinViewModel(),
    search: SearchViewModel = koinViewModel(),
    mapLoad: MapLoadWatch = koinInject(),
) {
    val state by published.state.collectAsStateWithLifecycle()
    val fares by priced.today.collectAsStateWithLifecycle()
    val picks by filter.picks.collectAsStateWithLifecycle()
    val map = (state as? MapState.Ready)?.map
    val opened = rememberOpened(shell, map)
    val where by location.state.collectAsStateWithLifecycle()
    val trip = rememberTrip(opened.direction, map, fares, where.where())
    val framing = rememberFraming(opened.destination)
    val near by nearby.near.collectAsStateWithLifecycle()
    val isSearching = rememberSearching(search, map, picks)
    val sheets = rememberSheets()
    var asked by rememberSaveable { mutableStateOf<Over?>(null) }
    // Nothing to narrow until the routes are in.
    val over = asked.takeUnless { it == Over.Filter && map == null }
    val cover = rememberCover(over)
    val ask = rememberLocationAsk(location)

    AskedOnStart(published, priced)
    CardWatch(opened, trip, trips = koinInject(), lists = koinInject())

    val sheet = sheets.glidingTo(sheets.shownFor(opened.destination, near, isSearching))
    CommuterScreen(
        sheet = sheet,
        credits = { Credits(map, mapCamera) },
        modifier = modifier,
        map = { room, isDocked ->
            MapPane(
                state = state,
                fares = fares,
                opened = opened,
                picks = picks,
                room = room,
                sheet = sheetOnMap(sheet, opened, isSearching).takeUnless { isDocked },
                streets = streets,
                camera = mapCamera,
                location = location,
                near = nearby,
                trip = trip,
                framing = framing,
                onTap = shell::openTapped,
                onAllDrawn = mapLoad::onDrawn,
            )
        },
        controls = {
            val isBare = !opened.isAnything && !isSearching
            Controls(location, ask, hasRoutes = map != null, isBare) { asked = it }
        },
        back = if (opened.isAnything) ({ BackButton(shell::back) }) else null,
        overview = if (trip != null && !framing.isWhole) ({ Overview(framing::ask) }) else null,
        notes = { Notes(published, state, opened, streets, ask, shell::retryLine) },
        news = { SlidingMessage(rememberFinishedNote()) },
        card = { isDocked ->
            val onNear = { way: NearWay -> mapCamera.openNear(near, way, map?.hotspots.orEmpty()) }
            Cards(opened, trip, near, sheets, isDocked, shell, search, ask.locate, onNear) {
                val behind = rememberBehind(shell, map)
                behind to rememberTrip(behind.direction, map, fares, where.where())
            }
        },
        over = cover?.let { { isWide -> OverCard(it, filter, map, isWide) { asked = null } } },
    )
}

/** Whether the search is open, which looks through what the filter leaves. */
@Composable
private fun rememberSearching(
    search: SearchViewModel,
    map: PublishedMap?,
    picks: Set<ModePick>,
): Boolean {
    val isOpen by search.isOpen.collectAsStateWithLifecycle()
    LaunchedEffect(map, picks) { search.show(map, picks) }
    // The last that Back closes: the cards, and then what covers them, come after it.
    BackHandler(enabled = isOpen, onBack = search::close)
    return isOpen
}

/** The search is over the first cards, and under all that is opened from it. */
private fun sheetOnMap(
    sheet: SheetState,
    opened: Opened,
    isSearching: Boolean,
): SheetOnMap =
    SheetOnMap(
        state = sheet,
        level = opened.level + if (isSearching) 1 else 0,
        isCard = opened.isAnything,
        holds = opened.destination,
    )

/** Each time the app comes to the front, the site is asked whether its files changed. */
@Composable
private fun AskedOnStart(
    published: PublishedMapViewModel,
    priced: FaresViewModel,
) {
    val activity = LocalActivity.current
    LifecycleStartEffect(published, priced) {
        published.refresh()
        priced.refresh()
        onStopOrDispose {
            // A phone that is only being turned has not been put away.
            if (activity?.isChangingConfigurations != true) {
                published.leave()
                priced.leave()
            }
        }
    }
}

/** @param isBare no card is open, so there is room for every button. */
@Composable
private fun Controls(
    location: LocationViewModel,
    ask: LocationAsk,
    hasRoutes: Boolean,
    isBare: Boolean,
    onOver: (Over) -> Unit,
) {
    val whereabouts by location.state.collectAsStateWithLifecycle()
    val follow by location.follow.collectAsStateWithLifecycle()
    val heading = location.heading.collectAsStateWithLifecycle()
    MapControls(
        look = locateLook(whereabouts, follow),
        heading = { heading.value },
        onLocate = ask.moveOn,
        onSettings = { onOver(Over.Settings) }.takeIf { isBare },
        onFilter = { onOver(Over.Filter) }.takeIf { isBare && hasRoutes },
    )
}

/** Once there is a map to credit: until then the loader has its place. */
@Composable
private fun Credits(
    map: PublishedMap?,
    mapCamera: MapCameraViewModel,
) {
    val hasOpened by mapCamera.hasOpened.collectAsStateWithLifecycle()
    AnimatedVisibility(
        visible = hasOpened,
        enter = fadeIn(tween(ParaMotion.GENTLE_MS, easing = ParaMotion.exit)),
        exit = ExitTransition.None,
    ) {
        MapCredits(map?.attribution)
    }
}

@Composable
private fun BackButton(onBack: () -> Unit) =
    RoundIconButton(stringResource(R.string.back), R.drawable.ic_arrow_left, onBack)

@Composable
private fun Overview(onOverview: () -> Unit) =
    PillButton(stringResource(R.string.overview), onOverview, icon = R.drawable.ic_overview)

/** The open route's whole line didn't come. Its overview stays, so this is said once, and low. */
@Composable
private fun LineNote(
    opened: Opened,
    onTryAgain: () -> Unit,
) {
    val isMissing = opened.direction != null && opened.line == LineState.Failed
    val tryAgain = Message.Action(stringResource(R.string.try_again), onTryAgain)
    val title = stringResource(R.string.line_failed)
    val why = stringResource(R.string.line_failed_why)
    val note = Message(title, why, isProblem = true, R.drawable.ic_alert, tryAgain)
    SlidingMessage(note.takeIf { isMissing })
}

/** What the app has to say, at the top of the map. */
@Composable
private fun Notes(
    published: PublishedMapViewModel,
    state: MapState,
    opened: Opened,
    streets: BasemapViewModel,
    ask: LocationAsk,
    onTryLineAgain: () -> Unit,
) {
    val basemap by streets.state.collectAsStateWithLifecycle()
    val isTooOld by published.isTooOld.collectAsStateWithLifecycle()
    val isBasemapMissing = basemap == BasemapState.Missing
    SlidingMessage(mapMessage(state, isBasemapMissing, published::tryAgain))
    SlidingMessage(tooOldMessage(onClose = published::closeWarning).takeIf { isTooOld })
    SlidingMessage(ask.note)
    LineNote(opened, onTryLineAgain)
    NotRefreshedPill(state)
}
