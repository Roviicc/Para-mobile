package ph.para.app.filter

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ph.para.app.R
import ph.para.app.design.ButtonVoice
import ph.para.app.design.ParaColors
import ph.para.app.design.PillButton
import ph.para.app.design.SwitchRow
import ph.para.app.sheet.OverSheet
import ph.para.shared.domain.ModePick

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
    OverSheet(
        title = stringResource(R.string.filter),
        isWide = isWide,
        onClose = onClose,
        modifier = modifier,
        foot = {
            FilterFoot(
                routeCount,
                onClear = { onPicks(emptySet()) },
                onClose,
                isOverTheBar = !isWide,
            )
        },
    ) {
        ModePick.entries.forEach { pick ->
            SwitchRow(
                modeName(pick),
                isOn = pick in picks,
                onToggle = { onPicks(picks.toggled(pick)) },
                icon = { ModeIcon(pick) },
            )
        }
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
