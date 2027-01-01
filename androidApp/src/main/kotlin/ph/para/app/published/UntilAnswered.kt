package ph.para.app.published

import kotlinx.coroutines.delay
import kotlin.time.Duration

/**
 * Asks, and asks again by itself for as long as the site answers that it is asked too often, after
 * the wait it gives each time.
 */
internal suspend fun untilAnswered(
    refusedFor: () -> Duration?,
    ask: suspend () -> Unit,
) {
    while (true) {
        ask()
        delay(refusedFor() ?: return)
    }
}
