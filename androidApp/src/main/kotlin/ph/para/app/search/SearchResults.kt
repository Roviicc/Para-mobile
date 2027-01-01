package ph.para.app.search

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ph.para.app.R
import ph.para.app.cards.badgeName
import ph.para.app.cards.iconOf
import ph.para.app.design.Icon
import ph.para.app.design.ParaColors
import ph.para.app.design.ParaText
import ph.para.app.design.ParaTextSizes
import ph.para.app.design.textStyle
import ph.para.shared.domain.PlaceMatch
import ph.para.shared.domain.RouteMatch
import ph.para.shared.model.HotspotKind

/**
 * What was found, the routes first and then the places, as on the website.
 *
 * @param isCurrent whether they are for the words in the field now, and not the ones before.
 */
@Composable
internal fun SearchResults(
    results: Results,
    isCurrent: Boolean,
    listState: LazyListState,
    listEnd: PaddingValues,
    onRoute: (RouteMatch) -> Unit,
    onPlace: (PlaceMatch) -> Unit,
    modifier: Modifier = Modifier,
) {
    val routes = stringResource(R.string.search_routes)
    val places = stringResource(R.string.search_places)
    val count = results.routes.size + results.places.size
    val isNone = isCurrent && count == 0 && results.typed.isNotBlank()
    Found(count, isCurrent)
    LazyColumn(modifier.fillMaxWidth(), listState, contentPadding = listEnd) {
        group(routes, results.routes, { "route-${it.routeId}" }) { route ->
            val kind = route.vehicle?.let { badgeName(it) } ?: stringResource(R.string.search_route)
            val count = route.directions.size
            ResultRow(
                icon = route.vehicle?.let { iconOf(it) } ?: R.drawable.ic_route,
                name = route.name,
                typed = results.typed,
                detail = pluralStringResource(R.plurals.search_directions, count, kind, count),
                onPick = { onRoute(route) },
            )
        }
        group(places, results.places, { "place-${it.label}" }) { place ->
            val isTerminal = place.box.kind == HotspotKind.Terminal
            ResultRow(
                icon = if (isTerminal) R.drawable.ic_terminal else R.drawable.ic_hintuan,
                name = place.label,
                typed = results.typed,
                detail = stringResource(if (isTerminal) R.string.terminal else R.string.hintuan),
                onPick = { onPlace(place) },
            )
        }
        if (isNone) {
            item {
                ParaText(
                    stringResource(R.string.search_none, results.typed),
                    Modifier
                        .padding(16.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                    textStyle(ParaTextSizes.baseLower),
                )
            }
        }
    }
}

/** How many were found, for TalkBack alone: it is there from the start, so each change is read. */
@Composable
private fun Found(
    count: Int,
    isCurrent: Boolean,
) {
    val words = pluralStringResource(R.plurals.search_found, count, count)
    Box(
        Modifier.size(1.dp).semantics {
            liveRegion = LiveRegionMode.Polite
            if (count > 0 && isCurrent) contentDescription = words
        },
    )
}

private fun <T> LazyListScope.group(
    title: String,
    rows: List<T>,
    key: (T) -> Any,
    row: @Composable (T) -> Unit,
) {
    if (rows.isEmpty()) return
    item(key = title) {
        ParaText(
            title,
            Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp).semantics { heading() },
            textStyle(ParaTextSizes.xs, FontWeight.SemiBold, ParaColors.textSecondary),
        )
    }
    items(rows, key) { row(it) }
}

@Composable
private fun ResultRow(
    @DrawableRes icon: Int,
    name: String,
    typed: String,
    detail: String,
    onPick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onPick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, 24.dp, ParaColors.textPrimary)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            MatchedText(name, typed)
            ParaText(detail, style = textStyle(ParaTextSizes.sm, color = ParaColors.textSecondary))
        }
    }
}

/** A name with the letters that were typed in bold. */
@Composable
private fun MatchedText(
    name: String,
    typed: String,
) {
    val at = name.indexOf(typed.trim(), ignoreCase = true)
    val words =
        AnnotatedString.Builder(name).apply {
            val bold = textStyle(ParaTextSizes.sm, FontWeight.Bold).toSpanStyle()
            if (at >= 0) addStyle(bold, at, at + typed.trim().length)
        }
    ParaText(words.toAnnotatedString(), style = textStyle(ParaTextSizes.sm))
}
