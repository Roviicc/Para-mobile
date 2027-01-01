package ph.para.app.placeholder

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ph.para.app.R
import ph.para.app.published.MapFailure
import ph.para.app.published.MapState
import ph.para.shared.data.Freshness
import ph.para.shared.model.PublishedMap

/**
 * Stands in for the owner's screens until they come: the map, with plain words under it for each
 * state it can be in. Nothing here is a design, and ticket 05 replaces all of it.
 *
 * @param map draws the map, in the room it is given.
 * @param location asks where the commuter is, and says what came of it.
 * @param open what is open over the map, drawn once there is a map.
 */
@Composable
internal fun PlaceholderScreen(
    state: MapState,
    isBasemapMissing: Boolean,
    onTryAgain: () -> Unit,
    modifier: Modifier = Modifier,
    map: @Composable (Modifier) -> Unit,
    location: @Composable () -> Unit,
    open: LazyListScope.(PublishedMap) -> Unit,
) {
    Column(modifier.fillMaxSize().background(Color.White).safeDrawingPadding()) {
        map(Modifier.fillMaxWidth().weight(1f))
        LazyColumn(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 16.dp)) {
            item {
                (state as? MapState.Ready)?.map?.attribution?.let { BasicText(it) }
                BasicText(stringResource(R.string.basemap_credits))
                if (isBasemapMissing) BasicText(stringResource(R.string.basemap_missing))
                // Read out when it changes, as nothing else tells TalkBack that it did.
                Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
                    MapStateWords(state, onTryAgain)
                }
            }
            item { location() }
            if (state is MapState.Ready) open(state.map)
        }
    }
}

@Composable
private fun MapStateWords(
    state: MapState,
    onTryAgain: () -> Unit,
) {
    when (state) {
        MapState.Loading -> {
            BasicText(stringResource(R.string.map_loading))
        }

        MapState.Empty -> {
            BasicText(stringResource(R.string.map_empty))
            PlaceholderButton(stringResource(R.string.try_again), onTryAgain)
        }

        is MapState.Ready -> {
            state.daysOld?.let { BasicText(mapAge(it)) }
            freshnessWords(state.freshness)?.let { BasicText(it) }
            if (state.freshness == Freshness.NotRefreshed) {
                PlaceholderButton(stringResource(R.string.try_again), onTryAgain)
            }
        }

        is MapState.Failed -> {
            BasicText(failureWords(state.why))
            // Asking again can't make this app newer.
            if (state.why != MapFailure.TooNew) {
                PlaceholderButton(stringResource(R.string.try_again), onTryAgain)
            }
        }
    }
}

@Composable
private fun mapAge(daysOld: Int): String =
    if (daysOld == 0) {
        stringResource(R.string.map_updated_today)
    } else {
        pluralStringResource(R.plurals.map_updated_days_ago, daysOld, daysOld)
    }

@Composable
private fun freshnessWords(freshness: Freshness): String? =
    when (freshness) {
        Freshness.Checking -> stringResource(R.string.map_checking)
        Freshness.Fresh -> null
        Freshness.NotRefreshed -> stringResource(R.string.map_not_refreshed)
    }

@Composable
private fun failureWords(why: MapFailure): String =
    when (why) {
        MapFailure.Unavailable -> stringResource(R.string.map_unavailable)
        MapFailure.TooNew -> stringResource(R.string.map_too_new)
        MapFailure.Unreadable -> stringResource(R.string.map_unreadable)
    }
