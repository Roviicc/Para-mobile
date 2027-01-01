package ph.para.app.signboard

import coil3.network.NetworkClient
import coil3.network.NetworkRequest
import coil3.network.NetworkResponse
import kotlinx.coroutines.delay
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

private const val TOO_MANY_REQUESTS = 429
private val WAIT_IF_UNSAID = 60.seconds
private const val MOST_EXTRA_MS = 15_000L

/**
 * Takes a 429 as "try later": the picture stays loading, and is asked for again after the
 * `Retry-After` the site names, 60 seconds if it names none, and up to 15 more by chance, so that
 * phones don't all come back at once. Until then no other picture is asked for either. Leaving
 * the card cancels the wait, not the time the site asked for.
 */
internal class PatientNetworkClient(
    private val client: NetworkClient,
    private val onRefused: () -> Unit,
    private val time: TimeSource = TimeSource.Monotonic,
    private val random: Random = Random.Default,
) : NetworkClient {
    @Volatile
    private var notBefore: TimeMark? = null

    override suspend fun <T> executeRequest(
        request: NetworkRequest,
        block: suspend (response: NetworkResponse) -> T,
    ): T {
        while (true) {
            waitOut()
            val answer =
                client.executeRequest(request) { response ->
                    if (response.code == TOO_MANY_REQUESTS) {
                        holdFor(waitAfter(response))
                        onRefused()
                        Answer.Later
                    } else {
                        Answer.Given(block(response))
                    }
                }
            if (answer is Answer.Given) return answer.value
        }
    }

    // A later answer may name a shorter time than one before it. The longer one stands.
    private fun holdFor(wait: Duration) {
        val held = notBefore?.let { -it.elapsedNow() }
        if (held == null || wait > held) notBefore = time.markNow() + wait
    }

    private suspend fun waitOut() {
        // Looked at again after each wait: another picture may have been told to wait longer.
        while (true) {
            val left = notBefore?.let { -it.elapsedNow() } ?: return
            if (left <= Duration.ZERO) return
            delay(left)
        }
    }

    private fun waitAfter(response: NetworkResponse): Duration {
        val said =
            response.headers["Retry-After"]
                ?.trim()
                ?.toLongOrNull()
                ?.takeIf { it >= 0 }
        val wait = said?.seconds ?: WAIT_IF_UNSAID
        return wait + random.nextLong(MOST_EXTRA_MS + 1).milliseconds
    }

    private sealed interface Answer<out T> {
        data class Given<T>(
            val value: T,
        ) : Answer<T>

        data object Later : Answer<Nothing>
    }
}
