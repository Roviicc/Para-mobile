package ph.para.app.cards

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ph.para.app.R
import ph.para.app.design.Icon
import ph.para.app.design.ParaRadii
import ph.para.app.design.ParaText
import ph.para.app.design.ParaTextSizes
import ph.para.app.design.surface
import ph.para.app.design.textStyle
import ph.para.app.explore.cardGlow
import ph.para.shared.domain.CardRow
import ph.para.shared.domain.RouteCard
import ph.para.shared.domain.endStationCode
import ph.para.shared.domain.startStationCode
import ph.para.shared.model.Direction
import ph.para.shared.model.Livery
import ph.para.shared.model.Vehicle

/** A place, and where its routes go by one kind of ride. */
@Composable
internal fun PlaceRoutesCard(
    card: RouteCard,
    onRoute: (Direction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val look = lookOf(card.livery)
    Column(
        modifier
            .fillMaxWidth()
            .surface(RectangleShape, look.list.rest, look.shadows)
            .clipToBounds()
            // The website's E-Jeep card is the one with no glow.
            .then(if (card.livery == Livery.EJeep) Modifier else Modifier.cardGlow())
            .padding(top = 12.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CardMode(card, look)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ParaText(
                    card.from,
                    Modifier.weight(1f).semantics { heading() },
                    textStyle(ParaTextSizes.xl2, FontWeight.Bold, look.list.ink),
                )
                card.rows
                    .first()
                    .direction
                    .let(::startStationCode)
                    ?.let { Badge(it, look) }
            }
            Column {
                card.rows.forEach { row -> DestinationRow(row, look) { onRoute(row.direction) } }
            }
        }
    }
}

/** What is ridden: a picture for a road vehicle, and a train's line and bound beside it. */
@Composable
private fun CardMode(
    card: RouteCard,
    look: LiveryLook,
) {
    val vehicle = card.vehicle ?: return
    val isCarousel = vehicle == Vehicle.EdsaCarousel
    Row(
        Modifier.padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val isLine = card.railway != null && !isCarousel
        val isNamed = card.railway != null
        // A road vehicle's picture stands alone, so it has a name for TalkBack.
        val name = badgeName(vehicle).takeUnless { isNamed }
        Icon(iconOf(vehicle), if (isLine) 24.dp else 28.dp, look.list.ink, name = name)
        // The website has the Carousel's own mark over its bus. Its name tells it from a bus here.
        if (isNamed) Badge(badgeName(vehicle), look)
        card.bound?.let { Badge(boundName(it), look) }
    }
}

@Composable
internal fun Badge(
    words: String,
    look: LiveryLook,
    modifier: Modifier = Modifier,
) {
    ParaText(
        words,
        modifier
            .background(look.badge.fill, RoundedCornerShape(ParaRadii.md))
            .padding(horizontal = 6.dp),
        textStyle(ParaTextSizes.sm, FontWeight.SemiBold, look.badge.ink),
    )
}

@Composable
private fun DestinationRow(
    row: CardRow,
    look: LiveryLook,
    onOpen: () -> Unit,
) {
    val presses = remember { MutableInteractionSource() }
    val isPressed by presses.collectIsPressedAsState()
    Column(
        Modifier
            .fillMaxWidth()
            .background(if (isPressed) look.list.pressed else Color.Transparent)
            .clickable(presses, indication = null, role = Role.Button, onClick = onOpen)
            .heightIn(min = 36.dp)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(R.drawable.ic_circle_arrow_right, 16.dp, look.list.ink)
            ParaText(
                row.to,
                Modifier.weight(1f),
                textStyle(ParaTextSizes.baseLower, FontWeight.SemiBold, look.list.ink),
            )
            endStationCode(row.direction)?.let { Badge(it, look) }
        }
        row.via?.let {
            ParaText(
                stringResource(R.string.route_via, it),
                style = textStyle(ParaTextSizes.sm, color = look.list.ink),
            )
        }
    }
}
