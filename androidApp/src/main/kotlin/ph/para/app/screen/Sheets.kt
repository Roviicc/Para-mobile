package ph.para.app.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import ph.para.app.near.NearRoutes
import ph.para.app.sheet.SheetRest
import ph.para.app.sheet.SheetState
import ph.para.app.sheet.rememberSheetState
import ph.para.app.shell.Destination

/** The sheets, each resting where it was left while another card is over it. */
@Stable
internal class Sheets(
    val explore: SheetState,
    val near: SheetState,
    val list: SheetState,
    val route: SheetState,
    val search: SheetState,
)

/** How much of the map a list or a trip opens over, as on the website. */
private const val CARD_SHARE = 0.45f

@Composable
internal fun rememberSheets(): Sheets {
    val atShare = SheetRest.Share(CARD_SHARE)
    val explore = rememberSheetState(SheetRest.Full, hasTwoRests = true)
    val near = rememberSheetState(atShare)
    val list = rememberSheetState(atShare)
    val route = rememberSheetState(atShare)
    val search = rememberSheetState(SheetRest.Full)
    return remember(explore, near, list, route, search) {
        Sheets(explore, near, list, route, search)
    }
}

/** The one that is in sight. */
internal fun Sheets.shownFor(
    destination: Destination,
    near: NearRoutes,
    isSearching: Boolean,
): SheetState =
    when (destination) {
        Destination.Routes -> {
            when {
                isSearching -> search
                near.cards.isEmpty() -> explore
                else -> this.near
            }
        }

        is Destination.RoutesHere, is Destination.Place -> {
            list
        }

        is Destination.Route -> {
            route
        }
    }

/**
 * Whether a sheet shown in another's place glides in from where that one stood, as on the website:
 * one opened over another, which stays behind it, and the search as it is raised and lowered. One
 * that comes back into sight stands where it was left. So do the first cards: they are no taller than
 * what they hold, and coming down from the search's height would show the map under them.
 */
internal fun Sheets.glidesIn(
    from: SheetState,
    to: SheetState,
): Boolean =
    when (to) {
        from -> false
        search -> from == near || from == explore
        route -> from != explore
        list -> from == near || from == search
        near -> from == search
        else -> false
    }

/** The sheet in sight, started from where the last one stood, where it [glidesIn]. */
@Composable
internal fun Sheets.glidingTo(shown: SheetState): SheetState {
    var last by remember(this) { mutableStateOf(shown) }
    // Before it is first drawn, so that it is never seen at its own height and then lower.
    DisposableEffect(this, shown) {
        // A tap on the search's field takes it all the way up, wherever it was let go before.
        val to = SheetRest.Full.takeIf { shown == search }
        if (glidesIn(from = last, to = shown)) shown.comeFrom(last.shownDp, to)
        last = shown
        onDispose {}
    }
    return shown
}
