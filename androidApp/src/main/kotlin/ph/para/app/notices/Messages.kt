package ph.para.app.notices

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import ph.para.app.R
import ph.para.app.location.LocationState
import ph.para.app.published.MapFailure
import ph.para.app.published.MapState
import ph.para.shared.data.Freshness

/** What the published map has to say for itself. Null while it is there to be seen. */
@Composable
internal fun mapMessage(
    state: MapState,
    isBasemapMissing: Boolean,
    onTryAgain: () -> Unit,
): Message? {
    val tryAgain = Message.Action(stringResource(R.string.try_again), onTryAgain)
    return when (state) {
        MapState.Loading -> {
            Message(stringResource(R.string.map_loading))
        }

        MapState.Empty -> {
            problem(R.string.map_empty, R.string.map_empty_why, tryAgain)
        }

        is MapState.Ready -> {
            if (isBasemapMissing) {
                problem(
                    R.string.basemap_missing,
                    R.string.basemap_missing_why,
                )
            } else {
                null
            }
        }

        is MapState.Failed -> {
            when (state.why) {
                MapFailure.Unavailable -> {
                    problem(R.string.map_unavailable, R.string.map_unavailable_why, tryAgain)
                }

                // The app asks again by itself, and sooner would only be refused.
                MapFailure.Busy -> {
                    problem(R.string.map_unavailable, R.string.map_busy_why)
                }

                // Asking again can't make this app newer.
                MapFailure.TooNew -> {
                    problem(R.string.map_too_new, R.string.map_too_new_why)
                }

                MapFailure.Unreadable -> {
                    problem(R.string.map_unreadable, R.string.map_unreadable_why, tryAgain)
                }
            }
        }
    }
}

/**
 * The stronger word for a copy that nobody has been able to check for two weeks. Null for any other,
 * which the pill is enough for.
 */
@Composable
internal fun tooOldMessage(
    state: MapState,
    onClose: () -> Unit,
): Message? {
    val ready = state as? MapState.Ready
    if (ready?.freshness != Freshness.NotRefreshed || !ready.isTooOld) return null
    return problem(R.string.map_too_old, R.string.map_too_old_why).copy(onClose = onClose)
}

/** Why there is no dot, once the commuter has asked for it. Null while there is nothing wrong. */
@Composable
internal fun locationMessage(
    state: LocationState,
    onClose: () -> Unit,
): Message? =
    when (state) {
        LocationState.Refused -> {
            problem(R.string.location_refused, R.string.location_refused_why)
                .copy(icon = R.drawable.ic_navigation, onClose = onClose)
        }

        LocationState.TurnedOff -> {
            problem(R.string.location_turned_off, R.string.location_turned_off_why)
                .copy(icon = R.drawable.ic_navigation, onClose = onClose)
        }

        LocationState.Looking -> {
            Message(stringResource(R.string.location_looking))
        }

        LocationState.NotAsked, is LocationState.At -> {
            null
        }
    }

@Composable
private fun problem(
    title: Int,
    body: Int,
    action: Message.Action? = null,
) = Message(
    title = stringResource(title),
    body = stringResource(body),
    isProblem = true,
    icon = R.drawable.ic_alert,
    action = action,
)
