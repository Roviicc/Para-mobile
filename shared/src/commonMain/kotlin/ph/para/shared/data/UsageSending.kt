package ph.para.shared.data

import ph.para.shared.domain.MOST_TRIES_A_DAY
import ph.para.shared.domain.isSettledBy
import ph.para.shared.domain.manilaDay
import ph.para.shared.domain.sendsAt
import ph.para.shared.domain.waitAfterUnsettled
import ph.para.shared.domain.waitBetweenNotes
import ph.para.shared.model.ManilaDay
import ph.para.shared.model.UsageLog
import ph.para.shared.model.UsageNote
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

/** How often a day's sending came to nothing. */
public data class FailedTries(
    val day: ManilaDay,
    val count: Int,
)

/** When to send next, to be handed back what had failed by then. */
public data class NextSending(
    val at: Instant,
    val failed: FailedTries? = null,
)

/** Sends the notes that are due, one each time it is run, and says when that is next. */
public class UsageSending(
    private val counter: UsageCounter,
    private val sender: UsageNoteSender,
    private val clock: Clock,
) {
    /**
     * When to send for the first time after the app is opened with nothing planned. Notes that wait
     * don't go at once, as that would tell when the phone was used.
     *
     * @return null when the counts are turned off.
     */
    public suspend fun first(): NextSending? =
        NextSending(sendsAt(manilaDay(clock.now()))).takeUnless { counter.isTurnedOff() }

    /**
     * A phone that can't keep its notes now, such as a full one, may tomorrow.
     *
     * @return null when there is nothing to send until the app is opened again, or the counts were
     *   turned off, which they may be while a note is on its way.
     */
    public suspend fun run(failed: FailedTries?): NextSending? =
        attempt { sendOne(failed) }.getOrElse { first() }.takeUnless { counter.isTurnedOff() }

    private suspend fun sendOne(failed: FailedTries?): NextSending? {
        val log = counter.closeDay()
        val note = log.unsent.firstOrNull()
        return when {
            note == null -> nextDayOf(log)

            // They may have been while the note was taken out, and it is deleted then.
            counter.isTurnedOff() -> null

            else -> send(note, failed)
        }
    }

    private suspend fun send(
        note: UsageNote,
        failed: FailedTries?,
    ): NextSending? {
        val answer = sender.send(note)
        return if (isSettledBy(answer.status)) {
            val left = counter.settle(note)
            val next = NextSending(clock.now() + waitBetweenNotes(), failed)
            next.takeIf { left.unsent.isNotEmpty() } ?: nextDayOf(left)
        } else {
            afterFailure(failed, answer.retryAfter)
        }
    }

    /** A day further ahead came of a wrong clock. The next open puts another in its place. */
    private fun nextDayOf(log: UsageLog): NextSending? {
        val tomorrow = manilaDay(clock.now() + 1.days)
        return log.counting?.takeIf { it.day <= tomorrow }?.let { NextSending(sendsAt(it.day)) }
    }

    private fun afterFailure(
        failed: FailedTries?,
        retryAfter: Duration?,
    ): NextSending {
        val now = clock.now()
        val today = manilaDay(now)
        val count = 1 + (failed?.takeIf { it.day == today }?.count ?: 0)
        val soonest = now + waitAfterUnsettled(retryAfter)
        // The last of today's tries: the next is tomorrow's first.
        val isLast = count >= MOST_TRIES_A_DAY
        return NextSending(
            at = if (isLast) maxOf(soonest, sendsAt(today)) else soonest,
            failed = FailedTries(today, count),
        )
    }
}
