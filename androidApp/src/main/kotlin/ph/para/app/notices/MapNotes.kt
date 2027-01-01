package ph.para.app.notices

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ph.para.app.R
import ph.para.app.design.ParaColors
import ph.para.app.design.ParaMotion
import ph.para.app.design.ParaRadii
import ph.para.app.design.ParaText
import ph.para.app.design.ParaTextSizes
import ph.para.app.design.glidesToItsPlace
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
    val ready = (state as? MapState.Ready)?.takeIf { it.freshness == Freshness.NotRefreshed }
    val words = ready?.let { stringResource(R.string.map_not_refreshed, ageOf(it)) }
    // Still read while it fades out.
    var last by remember { mutableStateOf(words.orEmpty()) }
    if (words != null) last = words
    AnimatedVisibility(
        visible = words != null,
        modifier = modifier,
        enter = fadeIn(fades),
        exit = fadeOut(fades),
    ) {
        ParaText(
            last,
            Modifier
                .glidesToItsPlace()
                .background(ParaColors.contentSecondary, CircleShape)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            textStyle(ParaTextSizes.xs, color = ParaColors.contentInverse),
        )
    }
}

@Composable
private fun ageOf(ready: MapState.Ready): String =
    when (val days = ready.daysOld) {
        null -> stringResource(R.string.map_age_unknown)
        0 -> stringResource(R.string.map_from_today)
        else -> pluralStringResource(R.plurals.map_days_old, days, days)
    }

/** As the website's note about the map's age goes (notices.tsx). */
private val fades = tween<Float>(ParaMotion.GENTLE_MS, easing = ParaMotion.exit)
