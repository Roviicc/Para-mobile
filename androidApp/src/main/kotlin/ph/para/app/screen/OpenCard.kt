package ph.para.app.screen

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ph.para.app.R
import ph.para.app.explore.DonationCard
import ph.para.app.explore.WaysToExplore
import ph.para.app.near.NearRoutes
import ph.para.app.placeholder.PlaceholderRoute
import ph.para.app.sheet.CardSheet
import ph.para.app.sheet.SheetState
import ph.para.app.shell.Destination
import ph.para.app.shell.ShellViewModel
import ph.para.shared.domain.NearWayRow
import ph.para.shared.model.Direction

/** The card for what is open. A new destination is one more branch. */
@Composable
internal fun OpenCard(
    opened: Opened,
    near: NearRoutes,
    sheets: Sheets,
    isDocked: Boolean,
    shell: ShellViewModel,
    onLocate: () -> Unit,
) {
    val nearList = rememberLazyListState()
    val openRoute = { direction: Direction -> shell.open(Destination.Route(direction.id)) }
    when (opened.destination) {
        Destination.Routes -> {
            if (near.cards.isEmpty()) {
                ExploreCard(sheets.explore, isDocked, onLocate)
            } else {
                val onWay = { row: NearWayRow -> openRoute(row.way.direction) }
                NearList(near, sheets.near, isDocked, nearList, onWay)
            }
        }

        is Destination.RoutesHere -> {
            RoutesHereList(opened.listed, opened.isListGone, sheets.list, isDocked, openRoute)
        }

        is Destination.Route -> {
            CardSheet(stringResource(R.string.app_name), isDocked, sheets.route) { room ->
                if (!opened.isMapHere) return@CardSheet
                PlaceholderRoute(
                    direction = opened.direction,
                    line = opened.line,
                    onBack = shell::back,
                    onTryAgain = shell::retryLine,
                    modifier = Modifier.padding(horizontal = 16.dp).padding(room.listEnd),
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
    onLocate: () -> Unit,
) {
    val bar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val title = stringResource(R.string.explore_title)
    CardSheet(title, isDocked, sheet, isFitted = true) { room ->
        // It scrolls only when larger letters make it taller than the map.
        Column(Modifier.heightIn(max = room.atMost).verticalScroll(rememberScrollState())) {
            WaysToExplore(onLocate)
            DonationCard(bottomRoom = if (isDocked) 16.dp else maxOf(16.dp, bar))
        }
    }
}
