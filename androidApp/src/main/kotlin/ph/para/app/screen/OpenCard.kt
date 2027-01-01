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
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ph.para.app.R
import ph.para.app.explore.DonationCard
import ph.para.app.explore.WaysToExplore
import ph.para.app.placeholder.PlaceholderRoute
import ph.para.app.sheet.CardSheet
import ph.para.app.sheet.SheetState
import ph.para.app.shell.Destination
import ph.para.app.shell.ShellViewModel
import ph.para.shared.model.PublishedMap

/** The card for what is open. A new destination is one more branch. */
@Composable
internal fun OpenCard(
    destination: Destination,
    map: PublishedMap?,
    firstSheet: SheetState,
    routeSheet: SheetState,
    isDocked: Boolean,
    shell: ShellViewModel,
    onLocate: () -> Unit,
) {
    when (destination) {
        Destination.Routes -> {
            ExploreCard(firstSheet, isDocked, onLocate)
        }

        is Destination.Route -> {
            CardSheet(stringResource(R.string.app_name), isDocked, routeSheet) { room ->
                val line by shell.line.collectAsStateWithLifecycle()
                if (map == null) return@CardSheet
                PlaceholderRoute(
                    direction = map.directions.find { it.id == destination.directionId },
                    line = line,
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
