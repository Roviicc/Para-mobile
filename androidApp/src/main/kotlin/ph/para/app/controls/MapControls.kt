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

/** The map's round buttons, one over another: the filter, then "Where am I". */
@Composable
internal fun MapControls(
    location: LocationState,
    isFollowing: Boolean,
    onLocate: () -> Unit,
    modifier: Modifier = Modifier,
    onFilter: (() -> Unit)?,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (onFilter != null) {
            RoundIconButton(stringResource(R.string.filter), R.drawable.ic_filter, onFilter)
        }
        LocateButton(location, isFollowing, onLocate)
    }
}
