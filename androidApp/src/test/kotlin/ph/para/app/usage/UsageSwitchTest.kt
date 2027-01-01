package ph.para.app.usage

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import ph.para.shared.data.NextSending
import ph.para.shared.data.UsageCounter
import ph.para.shared.data.UsageNoteSender
import ph.para.shared.data.UsageSending
import ph.para.shared.data.UsageStore
import ph.para.shared.model.UsageEvent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

/** The phone's one job, for a test. */
private class MemoryNoteWork : NoteWork {
    var isPlanned = false

    override fun planIfNone(next: NextSending) {
        isPlanned = true
    }

    override suspend fun planNext(
        next: NextSending,
        isToRunAgain: Boolean,
    ) {
        isPlanned = true
    }

    override fun cancel() {
        isPlanned = false
    }
}

private class MemoryUsageStore : UsageStore {
    private var text: String? = null

    override suspend fun read(): String? = text

    override suspend fun write(text: String) {
        this.text = text
    }
}

class UsageSwitchTest {
    private val work = MemoryNoteWork()
    private var now = Instant.parse("2027-02-01T10:00:00+08:00")
    private val clock =
        object : Clock {
            override fun now() = now
        }
    private val isAsked = CompletableDeferred<Unit>()

    /** The server says nothing until this is complete, and then that it is too busy. */
    private val answer = CompletableDeferred<Unit>()
    private val client =
        HttpClient(
            MockEngine {
                isAsked.complete(Unit)
                answer.await()
                respond("", HttpStatusCode.ServiceUnavailable)
            },
        )

    private inner class Phone(
        private val test: TestScope,
    ) {
        private val dispatcher = StandardTestDispatcher(test.testScheduler)
        private val counter =
            UsageCounter(MemoryUsageStore(), "0.1.0", test, clock, { null }, dispatcher)
        private val sending =
            UsageSending(counter, UsageNoteSender(client, "https://x.example/"), clock)
        val notes = SendsNotes(work, sending, test)
        val switch = UsageSwitch(counter, notes, test)

        fun open() {
            counter.count(UsageEvent.Opened(isNewOpen = true, isFreshStart = true))
            notes.plan()
            test.testScheduler.advanceUntilIdle()
        }

        fun turn(isOn: Boolean) {
            switch.turn(isOn)
            test.testScheduler.advanceUntilIdle()
        }
    }

    @Test
    fun offLeavesNoJobAndOnPlansOne() =
        runTest {
            val phone = Phone(this)
            phone.open()
            assertTrue(work.isPlanned)
            phone.turn(isOn = false)
            assertFalse(work.isPlanned)
            phone.open()
            assertFalse(work.isPlanned)
            phone.turn(isOn = true)
            assertTrue(work.isPlanned)
        }

    @Test
    fun offWhileANoteIsOnItsWayLeavesNoJobAfterIt() =
        runTest {
            val phone = Phone(this)
            phone.open()
            now += 1.days
            val sending = launch { phone.notes.send(failed = null, isStopped = { false }) }
            isAsked.await()
            phone.turn(isOn = false)
            assertEquals(false, phone.switch.isOn.value)
            answer.complete(Unit)
            sending.join()
            testScheduler.advanceUntilIdle()
            assertFalse(work.isPlanned)
        }
}
