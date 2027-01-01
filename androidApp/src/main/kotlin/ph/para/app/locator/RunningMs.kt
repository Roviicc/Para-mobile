package ph.para.app.locator

import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.MotionDurationScale
import kotlin.coroutines.coroutineContext

private const val NANOS_PER_MS = 1_000_000f

/**
 * A clock that goes on with each frame, in milliseconds, for what never stops moving. It goes as fast
 * as the phone lets animations go, and stands while it has nothing to run for.
 */
@Composable
internal fun rememberRunningMs(isRunning: Boolean): FloatState {
    val ms = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(isRunning) {
        if (!isRunning) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) {
            val slowed = coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
            withFrameNanos { now ->
                if (slowed > 0) ms.floatValue += (now - last) / NANOS_PER_MS / slowed
                last = now
            }
        }
    }
    return ms
}
