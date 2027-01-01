package ph.para.app.sheet

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ph.para.app.R
import ph.para.app.design.ParaColors
import ph.para.app.design.ParaRadii
import ph.para.app.design.ParaShadows
import ph.para.app.design.ParaText
import ph.para.app.design.ParaTextSizes
import ph.para.app.design.RoundIconButton
import ph.para.app.design.surface
import ph.para.app.design.textStyle

private val CARD_WIDTH = 480.dp

private val BottomCenter = TransformOrigin(0.5f, 1f)

/**
 * The website's sheet over everything else, such as its filter: along the bottom on a phone, and a
 * card in the middle of a wide screen. Back closes it, and it shrinks as the back swipe goes on.
 *
 * @param rise how it comes and goes, and how a finger pulls it off. Null for at once, as the website's
 *   filter does.
 * @param foot what stays in sight under the rows. It keeps clear of the gesture bar by itself.
 */
@Composable
internal fun OverSheet(
    title: String,
    isWide: Boolean,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    rise: Rise? = null,
    foot: @Composable () -> Unit = {},
    rows: @Composable ColumnScope.() -> Unit,
) {
    // At the bottom, its foot reaches under the gesture bar and keeps its buttons clear of it.
    val density = LocalDensity.current
    val peek = rememberBackPeek(isEnabled = rise?.isLeaving != true, onBack = onClose)
    val sides = WindowInsetsSides.Horizontal + WindowInsetsSides.Top
    val insets = WindowInsets.safeDrawing.run { if (isWide) this else only(sides) }
    val round = ParaRadii.xl4
    val shape =
        if (isWide) {
            RoundedCornerShape(round)
        } else {
            RoundedCornerShape(topStart = round, topEnd = round)
        }
    Box(
        modifier.fillMaxSize().then(if (rise?.isLeaving == true) OutOfUse else Modifier),
        contentAlignment = if (isWide) Alignment.Center else Alignment.BottomCenter,
    ) {
        // TalkBack has Back and Close for what a finger does here.
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = rise?.share() ?: 1f }
                .background(ParaColors.surfaceTransparent)
                .pointerInput(onClose) { detectTapGestures { onClose() } },
        )
        Column(
            Modifier
                // From under the screen, and in the middle of a wide one too.
                .graphicsLayer {
                    translationY = (1 - (rise?.share() ?: 1f)) * size.height
                    // Loose from the sides, and at the bottom still on the screen's edge.
                    transformOrigin = if (isWide) TransformOrigin.Center else BottomCenter
                    scaleX = 1 - PEEK_SHRINKS_BY * peek.share()
                    scaleY = scaleX
                }.onSizeChanged { rise?.measure(with(density) { it.height.toDp().value }) }
                .then(if (isWide) Modifier.fillMaxHeight().wrapContentHeight() else Modifier)
                .windowInsetsPadding(insets)
                .padding(if (isWide) 16.dp else 0.dp)
                .then(if (isWide) Modifier.widthIn(max = CARD_WIDTH) else Modifier)
                .fillMaxWidth()
                .surface(shape, ParaColors.bgSurface, ParaShadows.bottomSheetTopShadow)
                .pullsOff(rise, onClose)
                // A tap on the card is not one on what lies under it.
                .pointerInput(Unit) {}
                .semantics { paneTitle = title },
        ) {
            Head(title, onClose)
            Column(
                Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(top = 8.dp, bottom = 16.dp),
                content = rows,
            )
            foot()
        }
    }
}

/** Still seen, and there for neither a finger nor TalkBack. */
private val OutOfUse =
    Modifier.clearAndSetSemantics {}.pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
            }
        }
    }

@Composable
private fun Head(
    title: String,
    onClose: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, top = 20.dp, end = 20.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ParaText(
            title,
            Modifier.weight(1f).semantics { heading() },
            textStyle(ParaTextSizes.lg, FontWeight.SemiBold),
        )
        RoundIconButton(
            stringResource(R.string.close),
            R.drawable.ic_close,
            onClose,
            size = 32.dp,
            iconSize = 20.dp,
        )
    }
}
