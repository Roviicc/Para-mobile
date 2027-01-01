package ph.para.app.screen

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TransformOrigin
import ph.para.app.near.NearRoutes
import ph.para.app.search.SearchViewModel
import ph.para.app.sheet.PANEL_WIDTH
import ph.para.app.sheet.peeksWith
import ph.para.app.sheet.rememberBackPeek
import ph.para.app.shell.ShellViewModel
import ph.para.app.trip.OpenTrip

/**
 * The open card, which Back closes. While a back swipe goes on it shrinks, over the card that Back
 * would show. The map stays still, so that the commuter keeps their place on it.
 *
 * @param behind what Back would show, and its trip. Worked out only while it is looked at.
 */
@Composable
internal fun Cards(
    opened: Opened,
    trip: OpenTrip?,
    near: NearRoutes,
    sheets: Sheets,
    isDocked: Boolean,
    shell: ShellViewModel,
    search: SearchViewModel,
    onLocate: () -> Unit,
    behind: @Composable () -> Pair<Opened, OpenTrip?>,
) {
    val lists = rememberCardLists()
    val card = @Composable { shown: Opened, itsTrip: OpenTrip? ->
        OpenCard(shown, itsTrip, near, sheets, lists, isDocked, shell, search, onLocate)
    }
    val peek = rememberBackPeek(opened.destination, isEnabled = opened.isAnything, shell::back)
    val isPeeking by remember(peek) { derivedStateOf { peek.share() > 0f } }
    if (isPeeking) {
        // Only looked at: TalkBack has the open card alone.
        Box(Covered) {
            val (below, itsTrip) = behind()
            card(below, itsTrip)
        }
    }
    Box(Modifier.peeksWith(peek) { middleOfCard(isDocked) }) { card(opened, trip) }
}

/** A sheet stays on the screen's bottom edge, and the panel shrinks where it stands. */
private fun GraphicsLayerScope.middleOfCard(isDocked: Boolean): TransformOrigin =
    if (isDocked) {
        TransformOrigin((PANEL_WIDTH / 2).toPx() / size.width, pivotFractionY = 0.5f)
    } else {
        TransformOrigin(pivotFractionX = 0.5f, pivotFractionY = 1f)
    }
