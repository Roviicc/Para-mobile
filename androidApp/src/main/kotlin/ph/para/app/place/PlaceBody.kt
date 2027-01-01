package ph.para.app.place

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ph.para.app.R
import ph.para.app.cards.PlaceRoutesCard
import ph.para.app.design.Icon
import ph.para.app.design.ParaColors
import ph.para.app.design.ParaShadows
import ph.para.app.design.ParaText
import ph.para.app.design.ParaTextSizes
import ph.para.app.design.PillButton
import ph.para.app.design.surface
import ph.para.app.design.textStyle
import ph.para.shared.domain.HintuanCard
import ph.para.shared.domain.PlaceBox
import ph.para.shared.model.Direction
import ph.para.shared.model.HotspotKind

/** A hintuan or terminal: its boxes on the ground, and the routes that stop there. */
@Composable
internal fun PlaceBody(
    name: String,
    card: HintuanCard,
    selectedBoxId: String?,
    listEnd: PaddingValues,
    onBox: (boxId: String) -> Unit,
    onSwitch: () -> Unit,
    onRoute: (Direction) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(modifier.fillMaxWidth(), contentPadding = listEnd) {
        item {
            ParaText(
                name,
                Modifier
                    .padding(start = 12.dp, end = 12.dp, bottom = 16.dp)
                    .semantics { heading() },
                textStyle(ParaTextSizes.xl2, FontWeight.Black, ParaColors.contentPrimary),
            )
        }
        items(card.boxes, key = { it.box.id }) { box ->
            BoxRow(box, isSelected = box.box.id == selectedBoxId, onPick = { onBox(box.box.id) })
        }
        item { RouteCount(card, onSwitch) }
        items(card.cards, key = {
            it.rows
                .first()
                .direction.id
        }) { PlaceRoutesCard(it, onRoute) }
    }
}

@Composable
private fun BoxRow(
    box: PlaceBox,
    isSelected: Boolean,
    onPick: () -> Unit,
) {
    val isTerminal = box.box.kind == HotspotKind.Terminal
    val fill =
        if (isTerminal) {
            ParaColors.mapHotspotsCardTerminalSurface
        } else {
            ParaColors.mapHotspotsCardHintuanSurface
        }
    val shadows =
        if (isSelected) ParaShadows.routeCardPrimarySelected else ParaShadows.routeCardPrimary
    Row(
        Modifier
            .fillMaxWidth()
            .surface(RectangleShape, fill, shadows)
            .selectable(isSelected, role = Role.RadioButton, onClick = onPick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            if (isTerminal) R.drawable.ic_terminal else R.drawable.ic_hintuan,
            24.dp,
            ParaColors.contentInverse,
            name = stringResource(if (isTerminal) R.string.terminal else R.string.hintuan),
        )
        ParaText(
            box.label,
            Modifier.weight(1f),
            textStyle(ParaTextSizes.base, FontWeight.Medium, ParaColors.contentInverse),
        )
    }
}

/** How many routes pass, and the button that shows them the other way. */
@Composable
private fun RouteCount(
    card: HintuanCard,
    onSwitch: () -> Unit,
) {
    val count =
        card.cards
            .flatMap { it.rows }
            .distinctBy { it.direction.routeId }
            .size
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ParaText(
            if (count == 0) {
                stringResource(R.string.place_no_routes)
            } else {
                pluralStringResource(R.plurals.place_routes, count, count)
            },
            Modifier.weight(1f),
            textStyle(ParaTextSizes.base, FontWeight.Black, ParaColors.contentPrimary),
        )
        if (count > 0) {
            PillButton(
                stringResource(R.string.vice_versa),
                onSwitch,
                isSmall = true,
                isEnabled = card.switchTo != null,
            )
        }
    }
}
