package ph.para.app.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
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

/** The search leaves a strip of the map over it, as on the website. */
private const val SEARCH_SHARE = 0.93f

@Composable
internal fun rememberSheets(): Sheets {
    val atShare = SheetRest.Share(CARD_SHARE)
    val explore = rememberSheetState(SheetRest.Full, hasTwoRests = true)
    val near = rememberSheetState(atShare)
    val list = rememberSheetState(atShare)
    val route = rememberSheetState(atShare)
    val search = rememberSheetState(SheetRest.Share(SEARCH_SHARE))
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
