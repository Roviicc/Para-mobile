package ph.para.shared.domain

import ph.para.shared.model.ManilaDay
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.ZERO
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

/*
 * When a day's note is sent. Always at a random time, so that the time it arrives doesn't tell when
 * the phone was used, and phones don't all send at once.
 */

/** No earlier, or a phone whose clock is a few minutes fast would send before the day is over. */
private val EARLIEST = 1.hours
private val LATEST = 13.hours

private val LEAST_BETWEEN_NOTES = 2.hours
private val MOST_BETWEEN_NOTES = 4.hours
private val MOST_EXTRA_WAIT = 1.hours

/** As often as a note is tried in a day, when none of the answers settles it. */
public const val MOST_TRIES_A_DAY: Int = 3

/** When to send the note of a day: the next morning, or soon after noon. */
public fun sendsAt(
    day: ManilaDay,
    random: Random = Random.Default,
): Instant = day.plusDays(1).startsAt + random.nextDuration(EARLIEST, LATEST)

/** How long after one note the next goes, so that they don't arrive as one phone's week. */
public fun waitBetweenNotes(random: Random = Random.Default): Duration =
    random.nextDuration(LEAST_BETWEEN_NOTES, MOST_BETWEEN_NOTES)

/** How long to wait after an answer that doesn't settle a note, or none. */
public fun waitAfterUnsettled(
    retryAfter: Duration?,
    random: Random = Random.Default,
): Duration = (retryAfter ?: ZERO) + random.nextDuration(ZERO, MOST_EXTRA_WAIT)

private const val TAKEN = 204
private const val MALFORMED = 400
private const val TOO_LARGE = 413
private const val WRONG_TYPE = 415

/**
 * Whether a note is finished with: it was taken, or is wrong itself, and sending it again can't help.
 * After anything else it is kept: a server's error, a refusal, or a stop that may be lifted.
 *
 * @param status null when nothing answered.
 */
public fun isSettledBy(status: Int?): Boolean =
    status == TAKEN || status == MALFORMED || status == TOO_LARGE || status == WRONG_TYPE

private fun Random.nextDuration(
    from: Duration,
    until: Duration,
): Duration = nextLong(from.inWholeMilliseconds, until.inWholeMilliseconds).milliseconds
