package ph.para.app.trip

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ph.para.app.R
import ph.para.app.design.Icon
import ph.para.app.design.ParaColors
import ph.para.app.design.ParaRadii
import ph.para.app.design.ParaShadows
import ph.para.app.design.ParaText
import ph.para.app.design.ParaTextSizes
import ph.para.app.design.surface
import ph.para.app.design.textStyle
import ph.para.shared.domain.CardRow
import ph.para.shared.model.Direction

private const val UPSIDE_DOWN = 180f

/** The other routes that leave from a trip's start, folded under a tab until they are asked for. */
@Composable
internal fun MoreRoutes(
    from: String,
    routes: List<CardRow>,
    onRoute: (Direction) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (routes.isEmpty()) return
    var isOpen by rememberSaveable { mutableStateOf(false) }
    val more = pluralStringResource(R.plurals.trip_more, routes.size, routes.size)
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        if (isOpen) {
            ParaText(
                stringResource(R.string.trip_more_from, more, from),
                Modifier.fillMaxWidth().padding(start = 24.dp, top = 10.dp, end = 24.dp),
                textStyle(ParaTextSizes.xs, FontWeight.Medium, ParaColors.textSecondary),
            )
            routes.forEach { row -> OtherRoute(row, onOpen = { onRoute(row.direction) }) }
        }
        val words =
            if (isOpen) {
                stringResource(R.string.trip_less)
            } else {
                stringResource(R.string.trip_view_more, more)
            }
        Tab(words, isOpen, onTap = { isOpen = !isOpen })
    }
}

/** Under the ends' card while it is folded, as if pulled out from behind it. */
@Composable
private fun Tab(
    words: String,
    isOpen: Boolean,
    onTap: () -> Unit,
) {
    val round = ParaRadii.xl2
    val shape =
        if (isOpen) {
            RoundedCornerShape(topStart = round, topEnd = round)
        } else {
            RoundedCornerShape(bottomStart = round, bottomEnd = round)
        }
    Row(
        Modifier
            .surface(
                shape,
                ParaColors.bgSurface,
                if (isOpen) ParaShadows.tabInverse else ParaShadows.sm,
            ).clickable(role = Role.Button, onClick = onTap)
            .padding(start = 12.dp, top = 8.dp, end = 10.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ParaText(
            words,
            style = textStyle(ParaTextSizes.sm, FontWeight.Medium, ParaColors.textSecondary),
        )
        Icon(
            R.drawable.ic_chevron_down,
            20.dp,
            ParaColors.textSecondary,
            Modifier.rotate(if (isOpen) UPSIDE_DOWN else 0f),
        )
    }
}

@Composable
private fun OtherRoute(
    row: CardRow,
    onOpen: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onOpen)
            .heightIn(min = 48.dp)
            .padding(horizontal = 24.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(R.drawable.ic_arrow_right, 20.dp, ParaColors.textQuaternary, Modifier.offset(y = 1.dp))
        Column(Modifier.weight(1f)) {
            ParaText(row.to, style = textStyle(ParaTextSizes.base, FontWeight.SemiBold))
            row.via?.let { ParaText(stringResource(R.string.route_via, it)) }
        }
    }
}
