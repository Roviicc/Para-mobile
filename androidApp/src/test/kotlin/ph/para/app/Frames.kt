package ph.para.app

import androidx.compose.runtime.MonotonicFrameClock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.TestScope
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/** A frame each 16 ms of the test's own clock, or as slow as [each]. */
@OptIn(ExperimentalCoroutinesApi::class)
class Frames(
    private val scope: TestScope,
    private val each: Duration = 16.milliseconds,
) : MonotonicFrameClock {
    override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
        delay(each)
        return onFrame(scope.testScheduler.currentTime.milliseconds.inWholeNanoseconds)
    }
}
