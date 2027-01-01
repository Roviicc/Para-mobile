package ph.para.app.sheet

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import ph.para.app.R
import ph.para.app.design.ParaColors
import ph.para.app.design.ParaRadii
import ph.para.app.design.ParaShadows
import ph.para.app.design.surface

/** The website's panel on a wide screen. */
internal val PANEL_WIDTH = 384.dp

/** What a card is given to lay itself out with. */
internal class CardRoom(
    /** What a list ends with, so that its last row can be scrolled clear of everything. */
    val listEnd: PaddingValues,
    /** The tallest it may be. */
    val atMost: Dp,
)

/**
 * A card over the map: a sheet along the bottom that a finger moves, or on a wide screen a panel
 * that stands still at the side.
 *
 * @param title what TalkBack calls it when it opens.
 * @param isFitted never taller than what it holds.
 * @param body what it holds. It fills the width, and scrolls by itself when it can be too long.
 */
@Composable
internal fun CardSheet(
    title: String,
    isDocked: Boolean,
    state: SheetState,
    modifier: Modifier = Modifier,
    isFitted: Boolean = false,
    body: @Composable (CardRoom) -> Unit,
) {
    val named = modifier.semantics { paneTitle = title }
    if (isDocked) Panel(named, body) else Sheet(state, isFitted, named, body)
}

@Composable
private fun Panel(
    modifier: Modifier,
    body: @Composable (CardRoom) -> Unit,
) {
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    BoxWithConstraints(modifier.fillMaxSize()) {
        Column(
            Modifier
                .width(PANEL_WIDTH)
                .heightIn(max = maxHeight)
                .background(ParaColors.bgSurface)
                .padding(top = insets.calculateTopPadding()),
        ) {
            val bottom = PaddingValues(bottom = insets.calculateBottomPadding())
            body(CardRoom(listEnd = bottom, atMost = maxHeight))
        }
    }
}

@Composable
private fun Sheet(
    state: SheetState,
    isFitted: Boolean,
    modifier: Modifier,
    body: @Composable (CardRoom) -> Unit,
) {
    val density = LocalDensity.current
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    var contentDp by remember { mutableStateOf<Float?>(null) }
    BoxWithConstraints(modifier.fillMaxSize()) {
        // Full, it stops under the status bar, whose words stay readable over the map.
        val room = maxHeight - statusBar
        LaunchedEffect(state, room, contentDp, isFitted) {
            if (!isFitted || contentDp != null) {
                state.measured(room.value, contentDp.takeIf { isFitted })
            }
        }
        Column(
            Modifier
                .offset {
                    IntOffset(x = 0, y = (maxHeight - state.shownDp.dp).roundToPx())
                }.fillMaxWidth()
                .then(if (isFitted) Modifier else Modifier.height(room))
                .sheetDrag(state)
                .surface(SheetShape, ParaColors.bgSurface, ParaShadows.bottomSheetTopShadow)
                .onSizeChanged { contentDp = with(density) { it.height.toDp().value } },
        ) {
            Grabber(state)
            val hidden = (room.value - state.restingDp).coerceAtLeast(0f).dp
            val bottom = insets.calculateBottomPadding()
            val listEnd = PaddingValues(bottom = bottom + if (isFitted) 0.dp else hidden)
            body(CardRoom(listEnd = listEnd, atMost = room))
        }
    }
}

private val SheetShape =
    RoundedCornerShape(topStart = ParaRadii.xl2, topEnd = ParaRadii.xl2)

/** Drawn for the eye, and TalkBack's way to raise and lower what a finger drags. */
@Composable
private fun Grabber(state: SheetState) {
    val scope = rememberCoroutineScope()
    val raises = state.rest != SheetRest.Full
    val name = stringResource(if (raises) R.string.sheet_raise else R.string.sheet_lower)
    Box(
        Modifier.fillMaxWidth().semantics {
            contentDescription = name
            onClick(label = null) {
                scope.launch { state.step() }
                true
            }
        },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .padding(top = 8.dp, bottom = 10.dp)
                .size(width = 36.dp, height = 5.dp)
                .background(ParaColors.strokeSecondary, RoundedCornerShape(percent = 50)),
        )
    }
}
