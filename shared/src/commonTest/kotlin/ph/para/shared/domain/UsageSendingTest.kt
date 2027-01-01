package ph.para.shared.domain

import ph.para.shared.model.ManilaDay
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class UsageSendingTest {
    private val random = Random(1)

    private fun <T> many(block: () -> T): List<T> = List(1_000) { block() }

    @Test
    fun aDaysNoteGoesAtARandomTimeFromOneToOneTheNextDayInManila() {
        val times = many { sendsAt(ManilaDay("2027-02-01"), random) }
        val from = Instant.parse("2027-02-02T01:00:00+08:00")
        val until = Instant.parse("2027-02-02T13:00:00+08:00")
        assertTrue(times.all { it in from..until })
        assertTrue(times.min() < from + 1.hours && times.max() > until - 1.hours)
    }

    @Test
    fun notesGoHoursApart() =
        assertTrue(many { waitBetweenNotes(random) }.all { it in 2.hours..4.hours })

    @Test
    fun anUnsettledNoteWaitsAsLongAsItIsToldAndUpToAnHourMore() {
        assertTrue(
            many { waitAfterUnsettled(90.minutes, random) }.all { it in 90.minutes..150.minutes },
        )
        assertTrue(many { waitAfterUnsettled(null, random) }.all { it in Duration.ZERO..1.hours })
    }

    @Test
    fun onlyATakenOrAWrongNoteIsSettled() {
        assertEquals(List(4) { true }, listOf(204, 400, 413, 415).map(::isSettledBy))
        val others = listOf(null, 200, 302, 403, 404, 429, 500, 503)
        assertEquals(others.map { false }, others.map(::isSettledBy))
    }
}
