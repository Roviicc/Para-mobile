package ph.para.app.controls

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ph.para.app.R
import ph.para.app.design.Icon
import ph.para.app.design.ParaColors
import ph.para.app.design.RoundButton
import ph.para.app.location.LocationState

private const val RING_ALPHA = 0.15f

/** "Where am I". What it holds says whether the phone knows, and whether the map is on the spot. */
@Composable
internal fun LocateButton(
    state: LocationState,
    isFollowing: Boolean,
    onLocate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isLocated = state is LocationState.At
    val name =
        when {
            !isLocated -> R.string.locate_turn_on
            isFollowing -> R.string.locate_on_you
            else -> R.string.locate_show
        }
    RoundButton(stringResource(name), size = 48.dp, onClick = onLocate, modifier = modifier) {
        when {
            !isLocated -> Icon(R.drawable.ic_navigation_off, 28.dp, ParaColors.contentTertiary)
            isFollowing -> Icon(R.drawable.ic_navigation, 24.dp, ParaColors.contentPrimary)
            else -> SmallDot()
        }
    }
}

/** The commuter's dot as the map draws it, in its ring. */
@Composable
private fun SmallDot() {
    val ring = ParaColors.mapLocatorIndicatorOverlaySurface.copy(alpha = RING_ALPHA)
    Box(Modifier.background(ring, CircleShape).padding(8.dp)) {
        Box(Modifier.background(ParaColors.surface, CircleShape).padding(2.dp)) {
            Box(Modifier.size(12.dp).background(ParaColors.brandSurface, CircleShape))
        }
    }
}
