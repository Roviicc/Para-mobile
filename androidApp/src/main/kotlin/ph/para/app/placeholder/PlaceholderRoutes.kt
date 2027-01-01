package ph.para.app.placeholder

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import ph.para.app.R
import ph.para.app.shell.LineState
import ph.para.shared.model.Direction

/** Every direction by name: what the map draws, as words. */
internal fun LazyListScope.placeholderRoutes(
    directions: List<Direction>,
    onRouteOpen: (Direction) -> Unit,
) {
    items(directions, key = { it.id }) { direction ->
        PlaceholderButton(direction.title, onClick = { onRouteOpen(direction) })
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
    Column(modifier) {
        PlaceholderButton(stringResource(R.string.back_to_routes), onBack)
        if (direction == null) {
            BasicText(stringResource(R.string.route_gone))
            return@Column
        }
        BasicText(direction.title)
        when (line) {
            LineState.Loading -> {
                BasicText(stringResource(R.string.line_loading))
            }

            is LineState.Ready -> {
                if (line.line == null) BasicText(stringResource(R.string.line_none))
            }

            LineState.Failed -> {
                BasicText(stringResource(R.string.line_failed))
                PlaceholderButton(stringResource(R.string.try_again), onTryAgain)
            }
        }
    }
}

private val Direction.title: String get() = name ?: route.name
