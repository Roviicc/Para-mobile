package ph.para.app.offline

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import org.koin.androidx.compose.koinViewModel
import ph.para.app.R
import ph.para.app.design.confirm
import ph.para.app.notices.Message

/** How long the website's small message stays. */
private const val NOTE_MS = 4000L

/**
 * Says once that the offline map is on the phone, as its download ends with the app open, and lets the hand
 * feel it. Null while
 * there is nothing to say.
 */
@Composable
internal fun rememberFinishedNote(offline: OfflineMapViewModel = koinViewModel()): Message? {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val view = LocalView.current
    val accessibility = LocalAccessibilityManager.current
    // How many are being said: one more starts its time again.
    var said by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(offline, lifecycle, view) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            offline.finishes.collect {
                said++
                view.confirm()
            }
        }
    }
    LaunchedEffect(said) {
        if (said == 0) return@LaunchedEffect
        // Longer for whoever asked the phone for more time to read.
        val ms = accessibility?.calculateRecommendedTimeoutMillis(NOTE_MS, containsText = true)
        delay(ms ?: NOTE_MS)
        said = 0
    }
    return Message(stringResource(R.string.offline_finished), isSmall = true).takeIf { said > 0 }
}
