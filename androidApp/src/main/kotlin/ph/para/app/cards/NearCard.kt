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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ph.para.app.R
import ph.para.app.design.Icon
import ph.para.app.design.ParaText
import ph.para.app.design.ParaTextSizes
import ph.para.app.design.surface
import ph.para.app.design.textStyle
import ph.para.shared.domain.CardFare
import ph.para.shared.domain.NearRouteCard
import ph.para.shared.domain.NearWayRow

private const val LINE_ALPHA = 0.3f
private const val LARGE_LETTERS = 1.3f

/** Between two facts of one line, as on the website. */
internal const val BESIDE = " · "

/** A route near, and each way it goes from where it is boarded. */
@Composable
internal fun NearCard(
    card: NearRouteCard,
    isFromMiddle: Boolean,
    onWay: (NearWayRow) -> Unit,
    modifier: Modifier = Modifier,
) {
    val look = lookOf(card.livery)
    Column(
        modifier
            .fillMaxWidth()
            .surface(RectangleShape, look.near.rest, look.shadows)
            .padding(top = 12.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        NearHead(card, isFromMiddle, look.near.ink)
        val place = listOfNotNull(card.place, card.stationCode).joinToString(" ")
        if (place.isNotEmpty()) {
            ParaText(
                place,
                Modifier.padding(horizontal = 16.dp),
                textStyle(ParaTextSizes.baseLower, FontWeight.SemiBold, look.near.ink),
            )
        }
        Column(Modifier.padding(top = 4.dp)) {
            card.rows.forEach { row -> WayRow(row, look, onOpen = { onWay(row) }) }
        }
    }
}

@Composable
private fun NearHead(
    card: NearRouteCard,
    isFromMiddle: Boolean,
    ink: Color,
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp).heightIn(min = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        card.vehicle?.let { vehicle ->
            Icon(iconOf(vehicle), 24.dp, ink)
            ParaText(
                badgeName(vehicle),
                style = textStyle(ParaTextSizes.sm, FontWeight.SemiBold, ink),
            )
        }
        val from = if (isFromMiddle) R.string.near_from_middle else R.string.near_from_you
        val noFare = stringResource(R.string.near_no_fare).takeIf { card.hasNoFare }
        ParaText(
            listOfNotNull(stringResource(from, card.distance), noFare).joinToString(BESIDE),
            Modifier.weight(1f),
            textStyle(ParaTextSizes.sm, FontWeight.Medium, ink),
        )
    }
}

@Composable
private fun WayRow(
    row: NearWayRow,
    look: LiveryLook,
    onOpen: () -> Unit,
) {
    val presses = remember { MutableInteractionSource() }
    val isPressed by presses.collectIsPressedAsState()
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (isPressed) look.near.pressed else Color.Transparent)
            .clickable(presses, indication = null, role = Role.Button, onClick = onOpen)
            .padding(horizontal = 16.dp)
            .drawBehind {
                drawLine(
                    look.near.ink.copy(alpha = LINE_ALPHA),
                    Offset.Zero,
                    Offset(size.width, 0f),
                    1.dp.toPx(),
                )
            }.padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            if (row.isLoop) R.drawable.ic_ikot else R.drawable.ic_arrow_right,
            20.dp,
            look.near.ink,
        )
        val facts = distanceAndFare(row)
        // Beside large letters there is no room left for the place's name.
        val isFactsUnder = LocalDensity.current.fontScale > LARGE_LETTERS
        Column(Modifier.weight(1f)) {
            ParaText(
                if (row.isLoop) stringResource(R.string.near_goes_around, row.to) else row.to,
                style = textStyle(ParaTextSizes.xl, FontWeight.Bold, look.near.ink),
            )
            noteOf(row)?.let {
                ParaText(it, style = textStyle(ParaTextSizes.sm, FontWeight.Medium, look.near.ink))
            }
            if (isFactsUnder) facts?.let { Facts(it, look.near.ink) }
        }
        if (!isFactsUnder) facts?.let { Facts(it, look.near.ink) }
    }
}

@Composable
private fun Facts(
    words: String,
    ink: Color,
) = ParaText(words, style = textStyle(ParaTextSizes.baseLower, FontWeight.SemiBold, ink))

@Composable
private fun noteOf(row: NearWayRow): String? =
    listOfNotNull(
        row.bound?.let { boundName(it) },
        row.via?.let { stringResource(R.string.route_via, it) },
        row.boardAt?.let { stringResource(R.string.near_board_at, it) },
    ).joinToString(BESIDE).ifEmpty { null }

@Composable
private fun distanceAndFare(row: NearWayRow): String? {
    val fare =
        when (val fare = row.fare) {
            CardFare.Free -> stringResource(R.string.fare_free)
            is CardFare.Pesos -> fare.regular
            null -> null
        }
    return listOfNotNull(row.distance, fare).joinToString(BESIDE).ifEmpty { null }
}
