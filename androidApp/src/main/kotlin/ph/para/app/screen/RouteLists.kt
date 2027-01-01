package ph.para.app.screen

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ph.para.app.R
import ph.para.app.cards.NearCard
import ph.para.app.cards.PlaceRoutesCard
import ph.para.app.explore.DonationCard
import ph.para.app.near.NearRoutes
import ph.para.app.sheet.CardSheet
import ph.para.app.sheet.SheetState
import ph.para.shared.domain.Listing
import ph.para.shared.domain.NearWayRow
import ph.para.shared.domain.compassWay
import ph.para.shared.domain.routeCards
import ph.para.shared.model.Direction

/** The website leaves this much under a list's last card. */
private val END_ROOM = 80.dp

/** The routes near the commuter, or near the middle of the map, the nearest first. */
@Composable
internal fun NearList(
    near: NearRoutes,
    sheet: SheetState,
    isDocked: Boolean,
    listState: LazyListState,
    onWay: (NearWayRow) -> Unit,
) {
    val title = if (near.isFromMiddle) R.string.near_title_middle else R.string.near_title
    CardSheet(stringResource(title), isDocked, sheet) { room ->
        LazyColumn(Modifier.fillMaxWidth(), listState, contentPadding = room.listEnd) {
            items(near.cards, key = { it.routeId }) { NearCard(it, near.isFromMiddle, onWay) }
            item { DonationCard(bottomRoom = END_ROOM) }
        }
    }
}

/** The routes whose lines were tapped, a card for each place and kind of ride. */
@Composable
internal fun RoutesHereList(
    directions: List<Direction>,
    sheet: SheetState,
    isDocked: Boolean,
    onRoute: (Direction) -> Unit,
) {
    val cards =
        remember(directions) {
            routeCards(directions, isBack = false, Listing.EveryLine, compassWay(near = null))
        }
    CardSheet(stringResource(R.string.list_title), isDocked, sheet) { room ->
        LazyColumn(Modifier.fillMaxWidth(), contentPadding = room.listEnd) {
            items(cards, key = { it.card }) { PlaceRoutesCard(it, onRoute) }
            item { DonationCard(bottomRoom = END_ROOM) }
        }
    }
}
