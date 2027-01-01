package ph.para.app.published

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlin.time.Duration

/**
 * Asks, and asks again by itself for as long as the site answers that it is asked too often.
 *
 * @param refusedFor the wait the site gave when it refused the last asking, or null when it did not.
 */
internal class PatientAsking(
    private val refusedFor: () -> Duration?,
) {
    /** Whether anyone is there to see what comes. A refused phone asks for nobody. */
    val isInFront = MutableStateFlow(true)

    suspend fun untilAnswered(ask: suspend () -> Unit) {
        while (true) {
            ask()
            delay(refusedFor() ?: return)
            isInFront.first { it }
        }
    }
}
