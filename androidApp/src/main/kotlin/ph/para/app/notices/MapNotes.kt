package ph.para.app.notices

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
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

/** Whose the map is. Its licences ask for these words wherever it is shown. */
@Composable
internal fun MapCredits(modifier: Modifier = Modifier) {
    ParaText(
        stringResource(R.string.map_credits),
        modifier
            .background(ParaColors.surfaceTransparentSecondary, RoundedCornerShape(ParaRadii.md))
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
        ready.daysOld?.let { pluralStringResource(R.plurals.map_days_old, it, it) }
            ?: stringResource(R.string.map_age_unknown)
    ParaText(
        stringResource(R.string.map_not_refreshed, age),
        modifier
            .background(ParaColors.contentSecondary, CircleShape)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        textStyle(ParaTextSizes.xs, color = ParaColors.contentInverse),
    )
}
