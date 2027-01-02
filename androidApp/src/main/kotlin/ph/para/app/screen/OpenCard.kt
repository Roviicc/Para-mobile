package ph.para.app.screen

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ph.para.app.R
import ph.para.app.design.ParaText
import ph.para.app.design.ParaTextSizes
import ph.para.app.design.textStyle
import ph.para.app.explore.DonationCard
import ph.para.app.explore.WaysToExplore
import ph.para.app.near.NearRoutes
import ph.para.app.search.SearchBar
import ph.para.app.search.SearchViewModel
import ph.para.app.sheet.CardSheet
import ph.para.app.sheet.SheetState
import ph.para.app.shell.Destination
import ph.para.app.shell.ShellViewModel
import ph.para.app.trip.OpenTrip
import ph.para.app.trip.TripBody
import ph.para.shared.domain.NearWay
import ph.para.shared.domain.NearWayRow
import ph.para.shared.model.Direction

/** The card for what is open. A new destination is one more branch. */
@Composable
internal fun OpenCard(
    opened: Opened,
    trip: OpenTrip?,
    near: NearRoutes,
    sheets: Sheets,
    lists: CardLists,
    isDocked: Boolean,
    shell: ShellViewModel,
    search: SearchViewModel,
    onLocate: () -> Unit,
    onNear: (NearWay) -> Unit,
) {
    val isSearching by search.isOpen.collectAsStateWithLifecycle()
    val openRoute = { direction: Direction -> shell.open(Destination.Route(direction.id)) }
    when (opened.destination) {
        Destination.Routes -> {
            if (isSearching) {
                SearchCard(search, sheets.search, isDocked, lists.found, shell)
            } else if (near.cards.isEmpty()) {
                ExploreCard(sheets.explore, isDocked, search::open, onLocate)
            } else {
                val onWay = { row: NearWayRow ->
                    onNear(row.way)
                    openRoute(row.way.direction)
                }
                NearList(near, sheets.near, isDocked, lists.near, search::open, onWay)
            }
        }

        is Destination.RoutesHere -> {
            RoutesHereList(opened.listed, opened.isListGone, sheets.list, isDocked, openRoute)
        }

        is Destination.Place -> {
            PlaceCard(opened, sheets.list, isDocked, shell)
        }

        is Destination.Route -> {
            TripSheet(opened, trip, sheets.route, isDocked, shell)
        }
    }
}

@Composable
private fun TripSheet(
    opened: Opened,
    trip: OpenTrip?,
    sheet: SheetState,
    isDocked: Boolean,
    shell: ShellViewModel,
) {
    // The trip before stays until the next is worked out, and TalkBack's place on the card with it.
    var last by remember { mutableStateOf<OpenTrip?>(null) }
    if (trip != null) last = trip
    val shown = last.takeIf { opened.direction != null }
    var isDiscounted by rememberSaveable { mutableStateOf(false) }
    val title =
        shown?.card?.let { card ->
            card.loopName?.let { stringResource(R.string.trip_loop_title, it) }
                ?: stringResource(R.string.trip_title, card.from, card.to)
        } ?: stringResource(R.string.trip_loading)
    val scrolled = rememberScrollState()
    // A trip leaves the status bar to the map, as on the website it leaves room for its Back button.
    CardSheet(title, isDocked, sheet, list = scrolled, goesToTheTop = false) { room ->
        when {
            shown != null -> {
                TripBody(
                    trip = shown.card,
                    signboards = shown.direction.signboards,
                    isDiscounted = isDiscounted,
                    onDiscounted = { isDiscounted = it },
                    scrolled = scrolled,
                    listEnd = room.listEnd,
                    onSwitch = {
                        shown.card.otherWay?.let { shell.turnTo(Destination.Route(it.id)) }
                    },
                    onOther = { shell.open(Destination.Route(it.id)) },
                )
            }

            opened.isMapHere -> {
                val isGone = opened.direction == null
                ParaText(
                    stringResource(if (isGone) R.string.trip_gone else R.string.trip_loading),
                    Modifier.padding(16.dp),
                    textStyle(ParaTextSizes.base),
                )
            }
        }
    }
}

/** With nothing open and no route near: the ways in, over the donation card. */
@Composable
private fun ExploreCard(
    sheet: SheetState,
    isDocked: Boolean,
    onSearch: () -> Unit,
    onLocate: () -> Unit,
) {
    val bar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val title = stringResource(R.string.explore_title)
    CardSheet(title, isDocked, sheet, isFitted = true) { room ->
        // It scrolls only when larger letters make it taller than the map.
        Column(Modifier.heightIn(max = room.atMost).verticalScroll(rememberScrollState())) {
            SearchBar(onSearch, Modifier.fieldRoom(isDocked))
            WaysToExplore(onLocate)
            DonationCard(bottomRoom = if (isDocked) 16.dp else maxOf(16.dp, bar))
        }
    }
}
