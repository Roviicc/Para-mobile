package ph.para.app.placeholder

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import ph.para.app.R
import ph.para.app.shell.LineState
import ph.para.shared.domain.directionEnds
import ph.para.shared.model.Direction

/** Every direction by name: what the map draws, as words. */
@Composable
internal fun PlaceholderRoutes(
    directions: List<Direction>,
    listState: LazyListState,
    onRouteOpen: (Direction) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(modifier, listState) {
        items(directions, key = { it.id }) { direction ->
            PlaceholderButton(endsOf(direction), onClick = { onRouteOpen(direction) })
        }
    }
}

/** @param direction null when it is no longer on the map. */
@Composable
internal fun PlaceholderRoute(
    direction: Direction?,
    line: LineState,
    onBack: () -> Unit,
    onTryAgain: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.verticalScroll(rememberScrollState())) {
        PlaceholderButton(stringResource(R.string.back_to_routes), onBack)
        if (direction == null) {
            BasicText(stringResource(R.string.route_gone))
            return@Column
        }
        BasicText(endsOf(direction))
        Announced { lineWords(direction, line)?.let { BasicText(it) } }
        if (line == LineState.Failed) {
            PlaceholderButton(stringResource(R.string.try_line_again), onTryAgain)
        }
    }
}

@Composable
private fun endsOf(direction: Direction): String {
    val (from, to) = directionEnds(direction)
    return stringResource(R.string.route_ends, from, to)
}

@Composable
private fun lineWords(
    direction: Direction,
    line: LineState,
): String? =
    when (line) {
        LineState.Loading -> {
            stringResource(R.string.line_loading)
        }

        is LineState.Ready -> {
            val hasNone = line.line == null && direction.line == null
            if (hasNone) stringResource(R.string.line_none) else null
        }

        LineState.Failed -> {
            stringResource(R.string.line_failed)
        }
    }
