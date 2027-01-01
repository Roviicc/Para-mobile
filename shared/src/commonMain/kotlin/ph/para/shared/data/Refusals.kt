package ph.para.shared.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/*
 * What to do when a server answers 429: this address asked for too much in a minute. A phone shares
 * its address with others on its mobile network, so a commuter may be refused for a crowd, and it
 * says nothing about the file: the app keeps what it has and asks again later.
 */

private val UNSAID_WAIT = 1.minutes

/** No longer than this, whatever the answer says. */
private val LONGEST_WAIT = 5.minutes

/** Phones refused together do not come back together: each adds up to this. */
private val SPREAD = 15.seconds

/**
 * How long to wait before asking again.
 *
 * @param retryAfter the answer's `Retry-After`, in seconds. A minute where it can't be read.
 */
public fun waitAfterRefusal(
    retryAfter: String?,
    random: Random = Random.Default,
): Duration {
    val asked =
        retryAfter
            ?.trim()
            ?.toIntOrNull()
            ?.takeIf { it > 0 }
            ?.seconds ?: UNSAID_WAIT
    val spread = random.nextLong(SPREAD.inWholeMilliseconds + 1).milliseconds
    return minOf(asked, LONGEST_WAIT) + spread
}

/** Which addresses were refused when last asked, and until when none of them is asked again. */
internal class Refusals(
    private val time: TimeSource,
) {
    // Replaced whole, as files are asked for on more than one thread.
    private val until = MutableStateFlow(emptyMap<String, TimeMark>())

    fun add(
        url: String,
        retryAfter: String?,
    ) = until.update { it + (url to time.markNow() + waitAfterRefusal(retryAfter)) }

    /** The refusal that stands, to be handed to [remove]. */
    fun of(url: String): TimeMark? = until.value[url]

    /**
     * The address was asked and not refused, whatever came of it. Only the refusal that stood when
     * it was asked is over: another asking at the same time may have been refused since.
     */
    fun remove(
        url: String,
        refusal: TimeMark?,
    ) = until.update { if (it[url] == refusal) it - url else it }

    /**
     * How long there is still to wait, nought once the address may be asked again. Null when the
     * last asking was not refused, which is not the same: one that was is still to be asked again.
     */
    fun waitFor(url: String): Duration? =
        until.value[url]?.elapsedNow()?.let { (-it).coerceAtLeast(Duration.ZERO) }
}
