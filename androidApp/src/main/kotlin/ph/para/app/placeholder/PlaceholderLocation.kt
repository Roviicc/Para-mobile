package ph.para.app.placeholder

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import ph.para.app.R
import ph.para.app.location.LocationState

@Composable
internal fun PlaceholderLocation(
    state: LocationState,
    onLocate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        PlaceholderButton(stringResource(R.string.where_am_i), onLocate)
        // Read out when it changes, as nothing else tells TalkBack that it did.
        Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
            locationWords(state)?.let { BasicText(it) }
        }
    }
}

@Composable
private fun locationWords(state: LocationState): String? =
    when (state) {
        LocationState.NotAsked -> null
        LocationState.Refused -> stringResource(R.string.location_refused)
        LocationState.TurnedOff -> stringResource(R.string.location_turned_off)
        LocationState.Looking -> stringResource(R.string.location_looking)
        is LocationState.At -> stringResource(R.string.location_at)
    }
