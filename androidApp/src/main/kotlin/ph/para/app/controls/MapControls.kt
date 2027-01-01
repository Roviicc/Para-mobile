package ph.para.app.controls

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ph.para.app.R
import ph.para.app.design.RoundIconButton
import ph.para.app.location.LocationState

/** The map's round buttons, one over another: settings, the filter, then "Where am I". */
@Composable
internal fun MapControls(
    location: LocationState,
    isFollowing: Boolean,
    onLocate: () -> Unit,
    modifier: Modifier = Modifier,
    onSettings: (() -> Unit)?,
    onFilter: (() -> Unit)?,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (onSettings != null) {
            RoundIconButton(stringResource(R.string.settings), R.drawable.ic_settings, onSettings)
        }
        if (onFilter != null) {
            RoundIconButton(stringResource(R.string.filter), R.drawable.ic_filter, onFilter)
        }
        LocateButton(location, isFollowing, onLocate)
    }
}
