package ph.para.shared.data

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import ph.para.shared.model.UsageEvent
import ph.para.shared.model.UsageLog
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

private val NOON = Instant.parse("2027-02-01T12:00:00+08:00")

class UsageSendingTest {
    private val store = MemoryUsageStore()
    private var now = NOON
    private val clock =
        object : Clock {
            override fun now() = now
        }

    /** What happens while the server is being asked. */
    private var whileAsked: suspend () -> Unit = {}

    /** What the server answers. Null for no signal. */
    private var status: HttpStatusCode? = HttpStatusCode.NoContent
    private var retryAfter: String? = null
    private val asked = mutableListOf<HttpRequestData>()
    private val bodies = mutableListOf<String>()

    private val client =
        HttpClient(
            MockEngine { request ->
                asked += request
                bodies += request.body.toByteArray().decodeToString()
                whileAsked()
                val headers =
                    retryAfter?.let { headersOf(HttpHeaders.RetryAfter, it) }
                        ?: headersOf(HttpHeaders.Location, "https://elsewhere.example/")
                respond("", status ?: throw IOException("No network"), headers)
            },
        )

    /** The app, started anew: nothing is carried over but what the phone kept. */
    private inner class Phone(
        private val test: TestScope,
    ) {
        val counter =
            UsageCounter(
                store,
                version = "0.1.0",
                scope = test,
                clock = clock,
                mapConfirmedAt = { null },
                dispatcher = StandardTestDispatcher(test.testScheduler),
            )
        val sending =
            UsageSending(counter, UsageNoteSender(client, UsageNoteSender.ADDRESS), clock)

        fun open() {
            counter.count(UsageEvent.Opened(isNewOpen = true, isFreshStart = true))
            test.testScheduler.advanceUntilIdle()
        }
    }

    private fun test(block: suspend TestScope.() -> Unit) = runTest { block() }

    private val kept: UsageLog get() = Json.decodeFromString(assertNotNull(store.text))

    private fun sentDays() =
        bodies.map {
            Json
                .parseToJsonElement(it)
                .jsonObject
                .getValue("day")
                .toString()
                .trim('"')
        }

    @Test
    fun aPhoneOpenedOnceAndRestartedSendsItsDay() =
        test {
            Phone(this).open()
            val planned = assertNotNull(Phone(this).sending.first()).at
            assertTrue(planned in NOON + 13.hours..NOON + 25.hours)
            now = planned
            assertNull(Phone(this).sending.run(failed = null))
            assertEquals(listOf("2027-02-01"), sentDays())
            assertEquals(emptyList(), kept.unsent)
            assertTrue(kept.hasOpenedBefore)
        }

    @Test
    fun theRequestHoldsTheNotesFieldsAndNothingThatTellsPhonesApart() =
        test {
            Phone(this).open()
            now += 1.days
            Phone(this).sending.run(failed = null)
            val request = asked.single()
            assertEquals(HttpMethod.Post, request.method)
            assertEquals("https://para.ph/api/counts", request.url.toString())
            assertEquals("application/json", request.body.contentType.toString())
            assertEquals("Para-Android", request.headers[HttpHeaders.UserAgent])
            val fixed = setOf(HttpHeaders.UserAgent, HttpHeaders.Accept, "Accept-Charset")
            assertEquals(emptySet(), request.headers.names() - fixed)
            val fields =
                "schema source day version opens opensOffline trips tripsShort searches " +
                    "searchesNone nearEmpty refused isStale isWeekFirst firstDay"
            assertEquals(
                fields.split(" ").toSet(),
                Json.parseToJsonElement(bodies.single()).jsonObject.keys,
            )
        }

    @Test
    fun aDayThatIsNotOverIsNotSentAndIsPlanned() =
        test {
            val phone = Phone(this)
            phone.open()
            val next = assertNotNull(phone.sending.run(failed = null))
            assertEquals(emptyList(), asked)
            assertTrue(next.at in NOON + 13.hours..NOON + 25.hours)
        }

    @Test
    fun anAppOpenedBeforeYesterdaysNoteWentPlansTodays() =
        test {
            val phone = Phone(this)
            phone.open()
            now += 21.hours
            phone.open()
            val next = assertNotNull(phone.sending.run(failed = null))
            assertEquals(listOf("2027-02-01"), sentDays())
            assertTrue(next.at in NOON + 37.hours..NOON + 49.hours)
        }

    @Test
    fun withNothingToSendNothingIsPlanned() =
        test {
            assertNull(Phone(this).sending.run(failed = null))
            assertEquals(emptyList(), asked)
        }

    @Test
    fun eightDaysWithNoSignalLeaveSevenNotesSentHoursApart() =
        test {
            val phone = Phone(this)
            repeat(8) {
                phone.open()
                now += 1.days
            }
            val sentAt = mutableListOf<Instant>()
            var next: NextSending? = NextSending(now)
            while (next != null) {
                now = next.at
                sentAt += now
                next = phone.sending.run(next.failed)
                assertEquals(sentAt.size, asked.size)
            }
            assertEquals((2..8).map { "2027-02-0$it" }, sentDays())
            assertTrue(sentAt.zipWithNext().all { (one, other) -> other - one >= 2.hours })
        }

    @Test
    fun onlyAnAnswerThatSettlesItLetsGoOfANote() =
        test {
            val phone = Phone(this)
            phone.open()
            now += 1.days
            val keeps =
                listOf(null, 200, 302, 403, 404, 429, 500).map { code ->
                    code?.let { HttpStatusCode.fromValue(it) }
                }
            for (answer in keeps) {
                status = answer
                assertNotNull(phone.sending.run(failed = null))
                assertEquals(1, kept.unsent.size, "after $answer")
            }
            // None was followed anywhere.
            assertEquals(keeps.size, asked.size)
            for (code in listOf(204, 400, 413, 415)) {
                val text = store.text
                status = HttpStatusCode.fromValue(code)
                assertNull(Phone(this).sending.run(failed = null))
                assertEquals(0, kept.unsent.size, "after $code")
                store.text = text
            }
        }

    @Test
    fun aRefusedNoteIsTriedThreeTimesADay() =
        test {
            val phone = Phone(this)
            phone.open()
            now = Instant.parse("2027-02-02T01:30:00+08:00")
            status = HttpStatusCode.TooManyRequests
            retryAfter = "7200"
            var failed: FailedTries? = null
            repeat(2) {
                val next = assertNotNull(phone.sending.run(failed))
                assertTrue(next.at - now in 2.hours..3.hours)
                now = next.at
                failed = next.failed
            }
            val tomorrow = assertNotNull(phone.sending.run(failed))
            val window = Instant.parse("2027-02-03T01:00:00+08:00")
            assertTrue(tomorrow.at in window..window + 12.hours)
            now = tomorrow.at
            retryAfter = null
            val again = assertNotNull(phone.sending.run(tomorrow.failed))
            assertTrue(again.at - now <= 60.minutes)
            assertEquals(1, again.failed?.count)
        }

    @Test
    fun aDayFromAClockFarAheadPlansNothingAndTheNextOpenDoes() =
        test {
            val phone = Phone(this)
            now += 1000.days
            phone.open()
            now = NOON
            assertNull(phone.sending.run(failed = null))
            phone.open()
            assertTrue(assertNotNull(phone.sending.first()).at < NOON + 2.days)
            now += 1.days
            phone.sending.run(failed = null)
            assertEquals(listOf("2027-02-01"), sentDays())
        }

    @Test
    fun aFullPhoneTriesAgainTheNextDay() =
        test {
            val phone = Phone(this)
            phone.open()
            now += 1.days
            store.isFull = true
            val next = assertNotNull(phone.sending.run(failed = null))
            assertTrue(next.at in now + 13.hours..now + 25.hours)
            assertEquals(emptyList(), asked)
        }

    @Test
    fun aPhoneThatFilledUpAfterTheNoteWasMadeDoesNotSendIt() =
        test {
            val phone = Phone(this)
            phone.open()
            now += 1.days
            status = null
            phone.sending.run(failed = null)
            assertEquals(1, kept.unsent.size)
            asked.clear()
            status = HttpStatusCode.NoContent
            store.isFull = true
            assertNotNull(phone.sending.run(failed = null))
            assertEquals(emptyList(), asked)
        }

    @Test
    fun aWaitNoOneCouldMeanIsNoLongerThanANoteIsKept() =
        test {
            val phone = Phone(this)
            phone.open()
            now += 1.days
            status = HttpStatusCode.ServiceUnavailable
            retryAfter = Long.MAX_VALUE.toString()
            val next = assertNotNull(phone.sending.run(failed = null))
            assertTrue(next.at - now <= 31.days)
        }

    @Test
    fun turnedOffNothingIsSentOrPlanned() =
        test {
            val phone = Phone(this)
            phone.open()
            now += 1.days
            phone.open()
            phone.counter.turn(isOn = false)
            assertNull(phone.sending.first())
            assertNull(phone.sending.run(failed = null))
            assertNull(Phone(this).sending.run(failed = null))
            assertEquals(emptyList(), asked)
        }

    @Test
    fun turnedOffWhileANoteIsOnItsWayPlansNoOther() =
        test {
            val phone = Phone(this)
            phone.open()
            now += 1.days
            whileAsked = { phone.counter.turn(isOn = false) }
            status = HttpStatusCode.ServiceUnavailable
            assertNull(phone.sending.run(failed = null))
            assertEquals(1, asked.size)
            assertEquals(emptyList(), kept.unsent)
        }

    @Test
    fun turnedOnAgainTheDaysSinceAreSent() =
        test {
            val phone = Phone(this)
            phone.open()
            phone.counter.turn(isOn = false)
            now += 1.days
            phone.counter.turn(isOn = true)
            assertNotNull(phone.sending.first())
            phone.open()
            now += 1.days
            phone.sending.run(failed = null)
            assertEquals(listOf("2027-02-02"), sentDays())
        }

    @Test
    fun turnedOffAsANoteIsTakenOutItIsNotSent() =
        test {
            val phone = Phone(this)
            phone.open()
            now += 1.days
            store.onWrite = {
                store.onWrite = {}
                launch { phone.counter.turn(isOn = false) }
                delay(1.milliseconds)
            }
            assertNull(phone.sending.run(failed = null))
            assertEquals(emptyList(), asked)
        }

    @Test
    fun countsThatCantBeReadNowAreNotTakenForTurnedOff() =
        test {
            store.isUnreadable = true
            assertNotNull(Phone(this).sending.first())
            assertNotNull(Phone(this).sending.run(failed = null))
        }

    @Test
    fun turnedOffOnAFullPhoneNothingIsSentOrPlanned() =
        test {
            val phone = Phone(this)
            phone.open()
            now += 1.days
            store.isFull = true
            phone.counter.turn(isOn = false)
            assertNull(phone.sending.first())
            assertNull(phone.sending.run(failed = null))
            assertEquals(emptyList(), asked)
        }
}
