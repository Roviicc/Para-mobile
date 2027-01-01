package ph.para.app.explore

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ph.para.app.R
import ph.para.app.design.Icon
import ph.para.app.design.ParaColors
import ph.para.app.design.ParaShadows
import ph.para.app.design.ParaText
import ph.para.app.design.ParaTextSizes
import ph.para.app.design.PillButton
import ph.para.app.design.surface
import ph.para.app.design.textStyle

private const val ART_ALPHA = 0.2f

/** The purple card under the first ones, and at a list's end. */
@Composable
internal fun DonationCard(
    modifier: Modifier = Modifier,
    bottomRoom: Dp = 16.dp,
) {
    Box(
        modifier
            .fillMaxWidth()
            .surface(RectangleShape, ParaColors.brandSurface, ParaShadows.routeCardFill)
            .clipToBounds()
            .cardGlow(),
    ) {
        Box(Modifier.matchParentSize(), contentAlignment = Alignment.TopEnd) {
            Icon(
                R.drawable.ic_navigation_off,
                size = 200.dp,
                color = ParaColors.textOnFill,
                modifier =
                    Modifier
                        .offset(
                            x = 10.dp,
                            y = (-8).dp,
                        ).requiredSize(200.dp)
                        .alpha(ART_ALPHA),
            )
        }
        Column(
            Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = bottomRoom),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                ParaText(
                    stringResource(R.string.donate_heading),
                    Modifier.semantics { heading() },
                    CardHeading,
                )
                ParaText(
                    stringResource(R.string.donate_why),
                    style = textStyle(ParaTextSizes.sm, color = ParaColors.textOnFill),
                )
            }
            // TODO: open the donation page once it has an address. The website's goes nowhere yet.
            PillButton(
                stringResource(R.string.donate),
                onClick = {},
                isSmall = true,
                isEnabled = false,
            )
        }
    }
}
