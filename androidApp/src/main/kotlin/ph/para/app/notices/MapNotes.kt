package ph.para.app.notices

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ph.para.app.R
import ph.para.app.design.ParaColors
import ph.para.app.design.ParaRadii
import ph.para.app.design.ParaText
import ph.para.app.design.ParaTextSizes
import ph.para.app.design.textStyle
import ph.para.app.published.MapState
import ph.para.shared.data.Freshness

/**
 * Whose the map is. Its licences ask for these words wherever it is shown.
 *
 * @param attribution the published map's own, which a tap shows whole.
 */
@Composable
internal fun MapCredits(
    attribution: String?,
    modifier: Modifier = Modifier,
) {
    var isWhole by rememberSaveable { mutableStateOf(false) }
    val credits = stringResource(R.string.map_credits)
    val whole = listOfNotNull(credits, attribution).joinToString("\n")
    val more = stringResource(if (isWhole) R.string.credits_less else R.string.credits_more)
    ParaText(
        if (isWhole) whole else credits,
        modifier
            .clickable(interactionSource = null, indication = null, onClickLabel = more) {
                isWhole = !isWhole
            }.background(ParaColors.surfaceTransparentSecondary, RoundedCornerShape(ParaRadii.md))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        textStyle(ParaTextSizes.xs, color = ParaColors.contentSecondary),
    )
}

/** Says that the map is the copy kept on the phone, and how old that is. */
@Composable
internal fun NotRefreshedPill(
    state: MapState,
    modifier: Modifier = Modifier,
) {
    val ready =
        (state as? MapState.Ready)?.takeIf { it.freshness == Freshness.NotRefreshed } ?: return
    val age =
        when (val days = ready.daysOld) {
            null -> stringResource(R.string.map_age_unknown)
            0 -> stringResource(R.string.map_from_today)
            else -> pluralStringResource(R.plurals.map_days_old, days, days)
        }
    ParaText(
        stringResource(R.string.map_not_refreshed, age),
        modifier
            .background(ParaColors.contentSecondary, CircleShape)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        textStyle(ParaTextSizes.xs, color = ParaColors.contentInverse),
    )
}
