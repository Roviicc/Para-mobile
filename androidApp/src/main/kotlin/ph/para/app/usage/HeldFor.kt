package ph.para.app.usage

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/** Long enough on the screen to be read, and longer than it takes to see that it was the wrong tap. */
internal val READ_AFTER = 2.seconds

/** Returns once this has been true for so long in all. The time it is false doesn't count. */
internal suspend fun Flow<Boolean>.awaitTrueFor(
    duration: Duration,
    time: TimeSource,
) {
    var left = duration
    while (true) {
        first { it }
        val since = time.markNow()
        withTimeoutOrNull(left) { first { !it } } ?: return
        left -= since.elapsedNow()
    }
}
