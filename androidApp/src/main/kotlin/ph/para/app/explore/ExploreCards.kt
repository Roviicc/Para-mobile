package ph.para.app.explore

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ph.para.app.R
import ph.para.app.design.Icon
import ph.para.app.design.ParaColors
import ph.para.app.design.ParaShadows
import ph.para.app.design.ParaText
import ph.para.app.design.ParaTextSizes
import ph.para.app.design.surface
import ph.para.app.design.textStyle

/** What a card's heading is set in. */
internal val CardHeading =
    textStyle(
        ParaTextSizes.lg,
        FontWeight.Bold,
        color = ParaColors.textOnFill,
        lineHeight = 26f,
    )

private val WayWords =
    textStyle(ParaTextSizes.sm, FontWeight.Medium, color = ParaColors.textOnFill)

/** The blue card shown while nothing is open and no route is near: two ways into the map. */
@Composable
internal fun WaysToExplore(
    onLocate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxWidth()
            .surface(RectangleShape, ParaColors.cardJeepFill, ParaShadows.routeCardFill)
            .clipToBounds()
            .cardGlow()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ParaText(
            stringResource(R.string.explore_heading),
            Modifier.semantics { heading() },
            CardHeading,
        )
        Way(R.drawable.ic_route, stringResource(R.string.explore_tap_a_line))
        Way(
            R.drawable.ic_location,
            stringResource(R.string.explore_turn_on_location),
            Modifier.clickable(role = Role.Button, onClick = onLocate),
        )
    }
}

@Composable
private fun Way(
    @DrawableRes icon: Int,
    words: String,
    modifier: Modifier = Modifier,
) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(icon, size = 20.dp, color = ParaColors.textOnFill)
        ParaText(words, style = WayWords)
    }
}
