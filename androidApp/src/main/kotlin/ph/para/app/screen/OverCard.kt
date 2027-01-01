package ph.para.app.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.androidx.compose.koinViewModel
import ph.para.app.filter.FilterSheet
import ph.para.app.filter.FilterViewModel
import ph.para.app.filter.routesLeft
import ph.para.app.offline.OfflineMapActions
import ph.para.app.offline.OfflineMapViewModel
import ph.para.app.offline.SettingsSheet
import ph.para.shared.model.PublishedMap

/**
 * The sheet that lies over everything else, joined to what it shows.
 *
 * @param risen how much of their way up the settings have come. The filter is there at once.
 */
@Composable
internal fun OverCard(
    over: Over,
    filter: FilterViewModel,
    map: PublishedMap?,
    isWide: Boolean,
    risen: () -> Float,
    onClose: () -> Unit,
) {
    when (over) {
        Over.Filter -> {
            val picks by filter.picks.collectAsStateWithLifecycle()
            val left = routesLeft(map?.directions.orEmpty(), picks)
            FilterSheet(picks, left, isWide, filter::pick, onClose)
        }

        Over.Settings -> {
            Settings(isWide, risen, onClose)
        }
    }
}

@Composable
private fun Settings(
    isWide: Boolean,
    risen: () -> Float,
    onClose: () -> Unit,
    offline: OfflineMapViewModel = koinViewModel(),
) {
    val state by offline.state.collectAsStateWithLifecycle()
    LaunchedEffect(offline) { offline.ask() }
    val actions =
        remember(offline) {
            OfflineMapActions(
                onDownload = offline::download,
                onRemove = offline::remove,
                onAskAgain = offline::ask,
                onWifiOnly = offline::setOnWifiOnly,
            )
        }
    SettingsSheet(state, actions, isWide, onClose, risen = risen)
}
