package ph.para.app.sheet

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import ph.para.app.R
import ph.para.app.design.ParaColors
import ph.para.app.design.ParaRadii
import ph.para.app.design.ParaShadows
import ph.para.app.design.surface
import ph.para.app.design.tick

/** The website's panel on a wide screen. */
internal val PANEL_WIDTH = 384.dp

/**
 * A card over the map: a sheet along the bottom that a finger moves, or on a wide screen a panel
 * that stands still at the side.
 *
 * @param title what TalkBack calls it when it opens.
 * @param list what scrolls in it, for a throw of the sheet to go on into. Null for nothing.
 * @param isFitted never taller than what it holds.
 * @param body what it holds. It fills the width, and scrolls by itself when it can be too long.
 */
@Composable
internal fun CardSheet(
    title: String,
    isDocked: Boolean,
    state: SheetState,
    modifier: Modifier = Modifier,
    list: ScrollableState? = null,
    isFitted: Boolean = false,
    body: @Composable (CardRoom) -> Unit,
) {
    // On the card itself. On all the room it may take, it would hide the map under it from TalkBack.
    val named = Modifier.semantics { paneTitle = title }
    if (isDocked) {
        Panel(
            modifier,
            named,
            body,
        )
    } else {
        Sheet(state, list, isFitted, modifier, named, body)
    }
}

@Composable
private fun Panel(
    modifier: Modifier,
    card: Modifier,
    body: @Composable (CardRoom) -> Unit,
) {
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    BoxWithConstraints(modifier.fillMaxSize()) {
        val tallest = maxHeight
        val side = insets.calculateStartPadding(LocalLayoutDirection.current)
        Column(
            card
                .width(PANEL_WIDTH + side)
                .heightIn(max = tallest)
                .background(ParaColors.bgSurface)
                .padding(start = side, top = insets.calculateTopPadding()),
        ) {
            val bottom = PaddingValues(bottom = insets.calculateBottomPadding())
            body(CardRoom(listEnd = bottom, atMost = tallest))
        }
    }
}

@Composable
private fun Sheet(
    state: SheetState,
    list: ScrollableState?,
    isFitted: Boolean,
    modifier: Modifier,
    card: Modifier,
    body: @Composable (CardRoom) -> Unit,
) {
    val density = LocalDensity.current
    val view = LocalView.current
    LaunchedEffect(state, view) { state.ends.reached.collect { view.tick() } }
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    var contentDp by remember { mutableStateOf<Float?>(null) }
    BoxWithConstraints(modifier.fillMaxSize()) {
        // Full, it stops under the status bar, whose words stay readable over the map.
        val tallest = maxHeight
        val room = tallest - statusBar
        val isMeasured = !isFitted || contentDp != null
        // Before it is drawn, or it would be out of sight for its first frame.
        DisposableEffect(state, room, contentDp, isFitted) {
            if (isMeasured) state.measure(room.value, contentDp.takeIf { isFitted })
            onDispose {}
        }
        LaunchedEffect(state, room, contentDp, isFitted) { if (isMeasured) state.goTo() }
        Column(
            card
                .offset {
                    IntOffset(x = 0, y = (tallest - state.shownDp.dp).roundToPx())
                }.fillMaxWidth()
                .then(if (isFitted) Modifier else Modifier.height(room))
                .sheetDrag(state, list)
                .surface(SheetShape, ParaColors.bgSurface, ParaShadows.bottomSheetTopShadow)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .onSizeChanged { contentDp = with(density) { it.height.toDp().value } },
        ) {
            Grabber(state)
            // Its full height has nothing to keep clear of, also while a finger has it there.
            val isFull by remember(state) { derivedStateOf { state.isFull } }
            val hidden = if (isFull) 0f else (room.value - state.restingDp).coerceAtLeast(0f)
            val bottom = insets.calculateBottomPadding()
            val listEnd = PaddingValues(bottom = bottom + if (isFitted) 0.dp else hidden.dp)
            body(CardRoom(listEnd = listEnd, atMost = room - GRABBER_HEIGHT))
        }
    }
}

private val SheetShape =
    RoundedCornerShape(topStart = ParaRadii.xl2, topEnd = ParaRadii.xl2)

private val GRABBER_HEIGHT = 23.dp

/** Raises and lowers the sheet with a tap, for whoever doesn't drag it. */
@Composable
private fun Grabber(state: SheetState) {
    val scope = rememberCoroutineScope()
    val presses = remember { MutableInteractionSource() }
    val raises = state.rest != SheetRest.Full
    val name = stringResource(if (raises) R.string.sheet_raise else R.string.sheet_lower)
    Box(
        Modifier
            .fillMaxWidth()
            .height(GRABBER_HEIGHT)
            .clickable(presses, indication = null, role = Role.Button) {
                scope.launch { state.step() }
            }.semantics { contentDescription = name },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .offset(y = (-1).dp)
                .size(width = 36.dp, height = 5.dp)
                .background(ParaColors.strokeSecondary, RoundedCornerShape(percent = 50)),
        )
    }
}
