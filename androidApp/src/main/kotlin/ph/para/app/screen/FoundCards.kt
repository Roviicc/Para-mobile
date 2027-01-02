package ph.para.app.screen

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import ph.para.app.R
import ph.para.app.design.ParaText
import ph.para.app.design.ParaTextSizes
import ph.para.app.design.textStyle
import ph.para.app.place.PlaceBody
import ph.para.app.search.Results
import ph.para.app.search.SearchField
import ph.para.app.search.SearchResults
import ph.para.app.search.SearchViewModel
import ph.para.app.sheet.CardSheet
import ph.para.app.sheet.SheetRest
import ph.para.app.sheet.SheetState
import ph.para.app.shell.Destination
import ph.para.app.shell.ShellViewModel
import ph.para.shared.domain.compassWay
import ph.para.shared.domain.hotspotLabel
import ph.para.shared.domain.restingDirections

/** The search, in the first card's place. What it opens stands over it, so Back comes back here. */
@Composable
internal fun SearchCard(
    search: SearchViewModel,
    sheet: SheetState,
    isDocked: Boolean,
    listState: LazyListState,
    shell: ShellViewModel,
) {
    val typed by search.typed.collectAsStateWithLifecycle()
    val results by search.results.collectAsStateWithLifecycle()
    // From the top for other words, and where it was left on the way back from a result.
    var shownFor by rememberSaveable { mutableStateOf(typed) }
    LaunchedEffect(results) {
        if (results.typed != typed) return@LaunchedEffect
        if (results.typed != shownFor) listState.scrollToItem(0)
        shownFor = results.typed
    }
    val scope = rememberCoroutineScope()
    val raise = {
        scope.launch { sheet.goTo(SheetRest.Full) }
        Unit
    }
    CardSheet(stringResource(R.string.search), isDocked, sheet, list = listState) { room ->
        SearchField(typed, search::type, onTap = raise, search::close, Modifier.fieldRoom(isDocked))
        SearchResults(
            results = if (typed.isBlank()) Results() else results,
            isCurrent = results.typed == typed,
            listState = listState,
            listEnd = room.listEnd,
            onRoute = { route ->
                search.pick()
                // The way round the map shows it at rest.
                val way = restingDirections(route.directions, compassWay(near = null))
                shell.open(Destination.Route((way.firstOrNull() ?: route.directions.first()).id))
            },
            onPlace = {
                search.pick()
                shell.open(Destination.Place(it.box.id))
            },
        )
    }
}

/** A hintuan's or terminal's card. */
@Composable
internal fun PlaceCard(
    opened: Opened,
    sheet: SheetState,
    isDocked: Boolean,
    shell: ShellViewModel,
) {
    val place = opened.place
    val title = place?.hotspot?.let(::hotspotLabel) ?: stringResource(R.string.hintuan)
    val listState = rememberLazyListState()
    CardSheet(title, isDocked, sheet, list = listState) { room ->
        if (place == null) {
            if (opened.isMapHere) {
                ParaText(
                    stringResource(R.string.place_gone),
                    Modifier.padding(16.dp),
                    textStyle(ParaTextSizes.base),
                )
            }
            return@CardSheet
        }
        PlaceBody(
            name = title,
            card = place.card,
            selectedBoxId = place.hotspot.id,
            listState = listState,
            listEnd = room.listEnd,
            onBox = { shell.turnTo(Destination.Place(it, place.isFlipped)) },
            onSwitch = {
                // The other way may leave from the box across the road.
                place.card.switchTo?.let {
                    shell.turnTo(Destination.Place(it.id, isFlipped = !place.card.isTheWayBack))
                }
            },
            onRoute = { shell.open(Destination.Route(it.id)) },
        )
    }
}
