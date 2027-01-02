package ph.para.app.screen

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ph.para.app.R
import ph.para.app.cards.NearCard
import ph.para.app.cards.PlaceRoutesCard
import ph.para.app.design.ParaText
import ph.para.app.design.ParaTextSizes
import ph.para.app.design.textStyle
import ph.para.app.explore.DonationCard
import ph.para.app.near.NearRoutes
import ph.para.app.search.SearchBar
import ph.para.app.sheet.CardSheet
import ph.para.app.sheet.SheetState
import ph.para.shared.domain.Listing
import ph.para.shared.domain.NearWayRow
import ph.para.shared.domain.compassWay
import ph.para.shared.domain.routeCards
import ph.para.shared.model.Direction

/** The website leaves this much under a list's last card. */
private val END_ROOM = 80.dp

/** Where the search field stands at the top of a card: right under a sheet's handle. */
internal fun Modifier.fieldRoom(isDocked: Boolean): Modifier {
    val top = if (isDocked) 2.dp else 0.dp
    return padding(start = 16.dp, top = top, end = 16.dp, bottom = 12.dp)
}

/** The routes near the commuter, or near the middle of the map, the nearest first. */
@Composable
internal fun NearList(
    near: NearRoutes,
    sheet: SheetState,
    isDocked: Boolean,
    listState: LazyListState,
    onSearch: () -> Unit,
    onWay: (NearWayRow) -> Unit,
) {
    val title = if (near.isFromMiddle) R.string.near_title_middle else R.string.near_title
    // From the top when the list is another point's, and where it was left on the way back to it.
    var shownTurn by rememberSaveable { mutableIntStateOf(near.turn) }
    LaunchedEffect(near.turn) {
        if (near.turn != shownTurn) listState.scrollToItem(0)
        shownTurn = near.turn
    }
    CardSheet(stringResource(title), isDocked, sheet, list = listState) { room ->
        SearchBar(onSearch, Modifier.fieldRoom(isDocked))
        LazyColumn(Modifier.fillMaxWidth(), listState, contentPadding = room.listEnd) {
            items(near.cards, key = { it.routeId }) { NearCard(it, near.isFromMiddle, onWay) }
            item { DonationCard(bottomRoom = END_ROOM) }
        }
    }
}

/**
 * The routes whose lines were tapped, a card for each place and kind of ride.
 *
 * @param isGone the map there is has none of them any more.
 */
@Composable
internal fun RoutesHereList(
    directions: List<Direction>,
    isGone: Boolean,
    sheet: SheetState,
    isDocked: Boolean,
    onRoute: (Direction) -> Unit,
) {
    val cards =
        remember(directions) {
            routeCards(directions, isBack = false, Listing.EveryLine, compassWay(near = null))
        }
    val listState = rememberLazyListState()
    CardSheet(stringResource(R.string.list_title), isDocked, sheet, list = listState) { room ->
        LazyColumn(Modifier.fillMaxWidth(), listState, contentPadding = room.listEnd) {
            if (isGone) {
                item {
                    ParaText(
                        stringResource(R.string.list_gone),
                        Modifier.padding(16.dp),
                        textStyle(ParaTextSizes.base),
                    )
                }
            }
            // By a direction, as a loop's card may share its place's name with another.
            items(cards, key = {
                it.rows
                    .first()
                    .direction.id
            }) { PlaceRoutesCard(it, onRoute) }
            item { DonationCard(bottomRoom = END_ROOM) }
        }
    }
}
