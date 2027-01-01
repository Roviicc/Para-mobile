package ph.para.app.filter

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ph.para.app.R
import ph.para.app.design.ButtonVoice
import ph.para.app.design.ParaColors
import ph.para.app.design.ParaRadii
import ph.para.app.design.ParaShadows
import ph.para.app.design.ParaText
import ph.para.app.design.ParaTextSizes
import ph.para.app.design.PillButton
import ph.para.app.design.RoundIconButton
import ph.para.app.design.Switch
import ph.para.app.design.surface
import ph.para.app.design.textStyle
import ph.para.shared.domain.ModePick

private val CARD_WIDTH = 480.dp

/**
 * Which kinds of ride the map and the lists show, over everything else.
 *
 * @param routeCount how many routes the picks leave.
 * @param isWide a card in the middle, in place of a sheet at the bottom.
 */
@Composable
internal fun FilterSheet(
    picks: Set<ModePick>,
    routeCount: Int,
    isWide: Boolean,
    onPicks: (Set<ModePick>) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val title = stringResource(R.string.filter)
    // At the bottom, its foot reaches under the gesture bar and keeps its buttons clear of it.
    val sides = WindowInsetsSides.Horizontal + WindowInsetsSides.Top
    val insets = WindowInsets.safeDrawing.run { if (isWide) this else only(sides) }
    val round = ParaRadii.xl4
    val shape =
        if (isWide) {
            RoundedCornerShape(
                round,
            )
        } else {
            RoundedCornerShape(topStart = round, topEnd = round)
        }
    Box(
        modifier.fillMaxSize(),
        contentAlignment = if (isWide) Alignment.Center else Alignment.BottomCenter,
    ) {
        // TalkBack has Back and Close for what a finger does here.
        Box(
            Modifier
                .fillMaxSize()
                .background(ParaColors.surfaceTransparent)
                .pointerInput(onClose) { detectTapGestures { onClose() } },
        )
        Column(
            Modifier
                .windowInsetsPadding(insets)
                .padding(if (isWide) 16.dp else 0.dp)
                .then(if (isWide) Modifier.widthIn(max = CARD_WIDTH) else Modifier)
                .fillMaxWidth()
                .surface(shape, ParaColors.bgSurface, ParaShadows.bottomSheetTopShadow)
                // A tap on the card is not one on what lies under it.
                .pointerInput(Unit) {}
                .semantics { paneTitle = title },
        ) {
            FilterHead(title, onClose)
            Column(
                Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(top = 8.dp, bottom = 16.dp),
            ) {
                ModePick.entries.forEach { pick ->
                    ModeRow(pick, isOn = pick in picks, onToggle = { onPicks(picks.toggled(pick)) })
                }
            }
            FilterFoot(
                routeCount,
                onClear = { onPicks(emptySet()) },
                onClose,
                isOverTheBar = !isWide,
            )
        }
    }
}

@Composable
private fun FilterHead(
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

@Composable
private fun ModeRow(
    pick: ModePick,
    isOn: Boolean,
    onToggle: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(isOn, role = Role.Switch) { onToggle() }
            .padding(horizontal = 20.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ModeIcon(pick)
        ParaText(
            modeName(pick),
            Modifier.weight(1f),
            textStyle(ParaTextSizes.base, FontWeight.Medium),
        )
        Switch(isOn)
    }
}

@Composable
private fun FilterFoot(
    routeCount: Int,
    onClear: () -> Unit,
    onClose: () -> Unit,
    isOverTheBar: Boolean,
) {
    Box(Modifier.fillMaxWidth().height(0.6.dp).background(ParaColors.strokeTertiary))
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (isOverTheBar) Modifier.navigationBarsPadding() else Modifier)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PillButton(stringResource(R.string.filter_clear), onClear, voice = ButtonVoice.Plain)
        PillButton(
            pluralStringResource(R.plurals.filter_show, routeCount, routeCount),
            onClose,
            voice = ButtonVoice.Primary,
        )
    }
}
