package ph.para.app.sheet

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import ph.para.app.R
import ph.para.app.design.LocalIsStill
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
 * @param goesToTheTop at full height it covers the whole screen, behind the status bar too. Otherwise it stops
 *   under that.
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
    goesToTheTop: Boolean = true,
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
        Sheet(state, list, isFitted, goesToTheTop, modifier, named, body)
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
    goesToTheTop: Boolean,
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
        val screen = maxHeight
        val room = screen - statusBar
        val above = if (goesToTheTop) statusBar else 0.dp
        val isMeasured = !isFitted || contentDp != null
        // Before it is drawn, or it would be out of sight for its first frame.
        DisposableEffect(state, room, above, contentDp, isFitted) {
            if (isMeasured) {
                val aboveDp = statusBar.value.takeIf { goesToTheTop }
                state.measure(room.value, contentDp.takeIf { isFitted }, aboveDp)
            }
            onDispose {}
        }
        LaunchedEffect(state, room, above, contentDp, isFitted) {
            if (isMeasured) state.goTo()
        }
        val isAsTallAsTheMap = (contentDp ?: 0f) >= room.value
        val near = rememberNearTop(state)
        val movesUp = if (goesToTheTop) HANDLE_ROOM_DP.dp else 0.dp
        Box(
            card
                .offset { IntOffset(x = 0, y = (screen - state.shownDp.dp).roundToPx()) }
                .fillMaxWidth()
                .then(
                    when {
                        !isFitted -> Modifier.height(room + above)
                        isAsTallAsTheMap -> Modifier.heightIn(min = room + above)
                        else -> Modifier
                    },
                ).sheetDrag(state, list),
        ) {
            SheetSurface(near, Modifier.matchParentSize())
            Column(
                Modifier
                    .fillMaxWidth()
                    .taller(movesUp.takeUnless { isFitted })
                    // Drawn lower and not laid out lower, or its list would be measured in each frame.
                    .graphicsLayer {
                        translationY = movedDownDp(near(), statusBar.value).dp.toPx()
                        clip = true
                    }.windowInsetsPadding(
                        WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal),
                    ).onSizeChanged { contentDp = with(density) { it.height.toDp().value } },
            ) {
                Spacer(Modifier.height(HANDLE_DP.dp))
                val bottom = insets.calculateBottomPadding()
                val listEnd = bottom + if (isFitted) 0.dp else roomBelow(state, above, movesUp)
                val atMost = room - HANDLE_DP.dp + movesUp
                body(CardRoom(listEnd = PaddingValues(bottom = listEnd), atMost = atMost))
            }
            Grabber(state, near)
        }
    }
}

/**
 * How much of what the sheet holds is below the screen once it rests, for its list to end clear of.
 *
 * @param above how much higher than the map the sheet goes.
 * @param movesUp how much taller than the sheet what it holds is.
 */
@Composable
private fun roomBelow(
    state: SheetState,
    above: Dp,
    movesUp: Dp,
): Dp {
    val hidden by remember(state) { derivedStateOf { state.hiddenDp } }
    val isFull by remember(state) { derivedStateOf { state.isFull } }
    // At the top, what it is taller by and has moved down comes to the status bar's height.
    return hidden.dp + if (isFull) above else maxOf(above, movesUp)
}

/** How near the screen's top the sheet stands, for whoever reads it as it is drawn. */
@Composable
internal fun rememberNearTop(state: SheetState): () -> Float {
    val isStill = LocalIsStill.current
    val near by remember(state, isStill) { derivedStateOf { nearTop(state.topDp, isStill) } }
    return remember(state, isStill) { { near } }
}

/** As tall as the sheet and so much more, which reaches below the screen. Null for its own height. */
private fun Modifier.taller(by: Dp?): Modifier =
    if (by == null) {
        this
    } else {
        layout { measurable, constraints ->
            val height = constraints.maxHeight + by.roundToPx()
            val placeable =
                measurable.measure(constraints.copy(minHeight = height, maxHeight = height))
            layout(placeable.width, constraints.maxHeight) { placeable.place(0, 0) }
        }
    }

/** The sheet's white, whose corners are square at the screen's top. By itself, as it may change each frame. */
@Composable
private fun SheetSurface(
    near: () -> Float,
    modifier: Modifier = Modifier,
) {
    val round = ParaRadii.xl2 * (1 - near())
    val shape = RoundedCornerShape(topStart = round, topEnd = round)
    Box(modifier.surface(shape, ParaColors.bgSurface, ParaShadows.bottomSheetTopShadow))
}

/**
 * Raises and lowers the sheet with a tap, for whoever doesn't drag it. At the screen's top its bar is
 * not drawn and takes no finger, and TalkBack still finds it there.
 */
@Composable
private fun Grabber(
    state: SheetState,
    near: () -> Float,
) {
    val scope = rememberCoroutineScope()
    val presses = remember { MutableInteractionSource() }
    val raises = state.rest != SheetRest.Full
    val name = stringResource(if (raises) R.string.sheet_raise else R.string.sheet_lower)
    val isGone by remember(near) { derivedStateOf { near() == 1f } }
    val step = { scope.launch { state.step() } }
    val press =
        if (isGone) {
            Modifier.semantics {
                role = Role.Button
                onClick {
                    step()
                    true
                }
            }
        } else {
            Modifier.clickable(presses, indication = null, role = Role.Button) { step() }
        }
    Box(
        Modifier
            .fillMaxWidth()
            .height(HANDLE_DP.dp)
            .then(press)
            .semantics { contentDescription = name },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .offset(y = (-1).dp)
                .graphicsLayer { alpha = 1 - near() }
                .size(width = 36.dp, height = 5.dp)
                .background(ParaColors.strokeSecondary, RoundedCornerShape(percent = 50)),
        )
    }
}
