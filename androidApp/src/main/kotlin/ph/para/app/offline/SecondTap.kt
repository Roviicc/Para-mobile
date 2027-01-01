package ph.para.app.offline

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.delay

/** Twice as long as Android gives the second tap of a double tap to come. */
internal const val SECOND_TAP_MS = 600L

/**
 * Keeps the second tap of a double tap from answering a question that the first one brought up.
 *
 * It counts from when the question is drawn and not from the tap: on a slow phone the second tap
 * waits for that too, and comes right after it.
 */
internal class SecondTap {
    private var isPast by mutableStateOf(false)

    suspend fun pass() {
        withFrameNanos {}
        delay(SECOND_TAP_MS)
        // Taps that came while the phone was busy are handed over before its next frame.
        withFrameNanos {}
        isPast = true
    }

    /** Does what an answer asks for, unless it may be that second tap. */
    fun guard(answer: () -> Unit) {
        if (isPast) answer()
    }
}

/** For a question that is in sight for as long as this is called. */
@Composable
internal fun rememberSecondTap(): SecondTap {
    val secondTap = remember { SecondTap() }
    LaunchedEffect(secondTap) { secondTap.pass() }
    return secondTap
}
