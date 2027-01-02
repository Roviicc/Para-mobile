package ph.para.app.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import ph.para.app.design.ParaColors
import ph.para.app.map.MapRoom
import ph.para.app.sheet.PANEL_WIDTH
import ph.para.app.sheet.SheetState
import ph.para.app.sheet.rememberHeightOn
import ph.para.app.sheet.rememberNearTop

/** Wide enough that the panel takes no more than half of it. */
private val DOCKED_FROM = PANEL_WIDTH * 2

/** The buttons ride on the sheet until only this much of the map shows, and go under it then. */
private val ROOM_FOR_BUTTONS = 260.dp

/** How a screen this wide lays out what is over its map. */
internal fun isDockedAt(width: Dp): Boolean = width >= DOCKED_FROM

/**
 * The map with everything over it: a card along the bottom with the map's buttons standing on it,
 * or on a wide screen the card at the side and the buttons in the far corner.
 *
 * @param sheet the card that is open, which the buttons stand on.
 * @param map draws the map under it all, told how much of it is covered.
 * @param back the button at the top that closes what is open.
 * @param overview the button that shows the whole route again, over the card.
 * @param notes what stands at the top: messages, and how old the map is.
 * @param credits whose the map is, which stands on the sheet too.
 * @param news what is said once, for a moment. Over everything, also while something covers the rest.
 * @param over what covers everything else, such as the filter. Null while nothing does.
 */
@Composable
internal fun CommuterScreen(
    sheet: SheetState,
    credits: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    map: @Composable (MapRoom, isDocked: Boolean) -> Unit,
    controls: @Composable () -> Unit,
    back: (@Composable () -> Unit)?,
    overview: (@Composable () -> Unit)?,
    notes: @Composable () -> Unit,
    news: @Composable () -> Unit,
    card: @Composable (isDocked: Boolean) -> Unit,
    over: (@Composable (isDocked: Boolean) -> Unit)?,
) {
    BoxWithConstraints(modifier.fillMaxSize().background(ParaColors.surfaceSecondary)) {
        val isDocked = isDockedAt(maxWidth)
        val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        // One and the same wherever it stands, so that closing a sheet doesn't say it again.
        val currentNews by rememberUpdatedState(news)
        val movedNews = remember { movableContentOf { currentNews() } }
        // At the screen's top a sheet is behind the status bar too, where there is no map in sight.
        val mapTall = maxHeight - statusBar
        val ridesTo = (maxHeight - ROOM_FOR_BUTTONS).coerceAtLeast(0.dp)
        Box(Modifier.fillMaxSize().then(if (over == null) Modifier else Covered)) {
            map(
                MapRoom(
                    left = if (isDocked) PANEL_WIDTH else 0.dp,
                    top = statusBar,
                    bottom = if (isDocked) 0.dp else minOf(sheet.restingDp.dp, mapTall),
                ),
                isDocked,
            )
            OnTheMap(sheet, credits, isDocked, ridesTo, controls, overview)
            back?.let {
                Box(
                    Modifier
                        .padding(start = if (isDocked) PANEL_WIDTH else 0.dp)
                        .safeDrawingPadding()
                        .padding(16.dp),
                ) { it() }
            }
            // A raised card goes over the button that goes back, and so keeps its title in sight.
            card(isDocked)
            Column(
                Modifier
                    .align(Alignment.TopCenter)
                    .then(if (isDocked) Modifier else Modifier.clearOfTheField(sheet))
                    .padding(start = if (isDocked) PANEL_WIDTH else 0.dp)
                    .safeDrawingPadding()
                    .padding(16.dp)
                    // Clear of the button that goes back.
                    .padding(start = if (back == null) 0.dp else 60.dp)
                    // Here before there are words, or TalkBack would not read them as they come.
                    .semantics { liveRegion = LiveRegionMode.Polite },
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (over == null) movedNews()
                notes()
            }
        }
        if (over != null) {
            over(isDocked)
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(start = if (isDocked) PANEL_WIDTH else 0.dp)
                    .safeDrawingPadding()
                    .padding(16.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            ) { movedNews() }
        }
    }
}

/** From where the messages stand, 16 under the status bar, to 12 under a field that is 12 under it. */
private val UNDER_THE_FIELD = 48.dp

/** With a sheet at the screen's top they stand under its first row, which stays in reach. */
@Composable
private fun Modifier.clearOfTheField(sheet: SheetState): Modifier {
    val near = rememberNearTop(sheet)
    return offset { IntOffset(x = 0, y = (UNDER_THE_FIELD * near()).roundToPx()) }
}

/** Under what covers it, none of it is there for TalkBack. */
internal val Covered = Modifier.clearAndSetSemantics {}

/** The buttons and the credits, which stand on the sheet and move with it. */
@Composable
private fun BoxScope.OnTheMap(
    sheet: SheetState,
    credits: @Composable () -> Unit,
    isDocked: Boolean,
    ridesTo: Dp,
    controls: @Composable () -> Unit,
    overview: (@Composable () -> Unit)?,
) {
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    val side = insets.calculateEndPadding(LocalLayoutDirection.current)
    val heightOn = rememberHeightOn(sheet)
    val ground = if (isDocked) insets.calculateBottomPadding() else 0.dp
    Box(
        Modifier
            .matchParentSize()
            .offset {
                val up = if (isDocked) 0.dp else minOf(heightOn().dp, ridesTo)
                IntOffset(x = 0, y = -up.roundToPx())
            },
    ) {
        Column(
            Modifier
                .align(if (isDocked) Alignment.BottomEnd else Alignment.BottomStart)
                // Clear of the panel, and of the buttons.
                .padding(start = if (isDocked) PANEL_WIDTH + 16.dp else 16.dp, end = 76.dp + side)
                .padding(bottom = ground + if (isDocked) 16.dp else 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = if (isDocked) Alignment.End else Alignment.Start,
        ) {
            overview?.invoke()
            credits()
        }
        Box(
            Modifier.align(Alignment.BottomEnd).padding(16.dp).padding(end = side, bottom = ground),
        ) {
            controls()
        }
    }
}
