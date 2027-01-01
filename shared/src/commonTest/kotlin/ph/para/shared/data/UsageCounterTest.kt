package ph.para.shared.data

import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import ph.para.shared.model.DayCounts
import ph.para.shared.model.FirstDay
import ph.para.shared.model.ManilaDay
import ph.para.shared.model.MapLoad
import ph.para.shared.model.SearchOutcome
import ph.para.shared.model.UsageEvent
import ph.para.shared.model.UsageLog
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

class UsageCounterTest {
    private val store = MemoryUsageStore()
    private var now = Instant.parse("2027-02-01T10:00:00+08:00")
    private var confirmedAt: Instant? = null
    private val clock =
        object : Clock {
            override fun now() = now
        }
    private val opened = UsageEvent.Opened(isNewOpen = true, isFreshStart = true)

    private fun TestScope.counter() =
        UsageCounter(
            store,
            version = "0.1.0",
            scope = this,
            clock = clock,
            mapConfirmedAt = { confirmedAt },
            dispatcher = StandardTestDispatcher(testScheduler),
        )

    private fun TestScope.count(vararg events: UsageEvent) {
        val counter = counter()
        events.forEach(counter::count)
        testScheduler.advanceUntilIdle()
    }

    private val kept: UsageLog get() = Json.decodeFromString(assertNotNull(store.text))
    private val counts: DayCounts get() = assertNotNull(kept.counting)

    @Test
    fun eachEventMovesItsOwnNumber() =
        runTest {
            count(
                opened,
                UsageEvent.TripLookedUp,
                UsageEvent.TripClosedEarly,
                UsageEvent.Searched(SearchOutcome.Nothing),
                UsageEvent.SearchEnded,
                UsageEvent.NoneNear,
                UsageEvent.Unanswered,
                UsageEvent.Refused,
                UsageEvent.MapTimed(MapLoad.Within4),
            )
            val numbers =
                with(counts) {
                    listOf(
                        opens,
                        trips,
                        tripsShort,
                        searches,
                        searchesNone,
                        nearEmpty,
                        opensOffline,
                        refused,
                    )
                }
            assertEquals(List(8) { 1 }, numbers)
            assertEquals(MapLoad.Within4, counts.mapLoad)
            assertEquals("0.1.0", counts.version)
        }

    @Test
    fun aListSeenOnTheFirstDayIsTold() =
        runTest {
            count(opened, UsageEvent.RoutesSeen)
            assertEquals(FirstDay.Routes, counts.firstDay)
        }

    @Test
    fun theCountsOutliveTheApp() =
        runTest {
            count(opened, UsageEvent.TripLookedUp)
            count(opened, UsageEvent.TripLookedUp)
            assertEquals(2, counts.trips)
            assertEquals(2, counts.opens)
            assertNotNull(counts.firstDay)
        }

    @Test
    fun aTouchAfterMidnightOpensTheNewDayAndOneBeforeWritesNothing() =
        runTest {
            count(opened)
            val writes = store.writes
            count(UsageEvent.Used)
            assertEquals(writes, store.writes)
            now += 1.days
            count(UsageEvent.Used)
            assertEquals("2027-02-02", counts.day.date)
            assertEquals(1, kept.unsent.size)
        }

    @Test
    fun anEventIsOfTheDayItHappened() =
        runTest {
            val counter = counter()
            counter.count(opened)
            now += 1.days
            testScheduler.advanceUntilIdle()
            assertEquals("2027-02-01", counts.day.date)
        }

    @Test
    fun aStaleMapIsNotedAsTheAppIsLeft() =
        runTest {
            confirmedAt = now - 20.days
            count(opened)
            assertEquals(false, counts.isStale)
            count(UsageEvent.Left)
            assertTrue(counts.isStale)
        }

    @Test
    fun aMapConfirmedAfterTheAppWasLeftDoesNotEndTheDayStale() =
        runTest {
            confirmedAt = now - 20.days
            count(opened, UsageEvent.Left)
            confirmedAt = now
            now += 1.days
            count(opened)
            assertEquals(false, kept.unsent.single().isStale)
        }

    @Test
    fun aFullPhoneDropsAnEventAndCountsTheNext() =
        runTest {
            val counter = counter()
            counter.count(opened)
            testScheduler.advanceUntilIdle()
            store.isFull = true
            counter.count(UsageEvent.TripLookedUp)
            testScheduler.advanceUntilIdle()
            store.isFull = false
            counter.count(UsageEvent.TripLookedUp)
            testScheduler.advanceUntilIdle()
            assertEquals(1, counts.trips)
        }

    @Test
    fun countsThatCantBeReadStartOverWithNoSecondFirstDay() =
        runTest {
            store.text = "not a log"
            count(opened)
            assertNull(counts.firstDay)
            assertEquals(1, counts.opens)
        }

    @Test
    fun whatANewerVersionAddedIsLeftOut() =
        runTest {
            store.text = """{"hasOpenedBefore":true,"isNew":1}"""
            count(opened)
            assertNull(counts.firstDay)
        }

    @Test
    fun turnedOffOnlyTheTwoMarksAreKeptAndNothingIsCounted() =
        runTest {
            val counter = counter()
            counter.count(opened)
            now += 1.days
            counter.count(opened)
            testScheduler.advanceUntilIdle()
            assertEquals(1, kept.unsent.size)
            counter.turn(isOn = false)
            val marks =
                UsageLog(hasOpenedBefore = true, lastWeek = ManilaDay("2027-02-01"), isOff = true)
            assertEquals(marks, kept)
            val writes = store.writes
            now += 7.days
            listOf(opened, UsageEvent.Used, UsageEvent.TripLookedUp, UsageEvent.Left)
                .forEach(counter::count)
            testScheduler.advanceUntilIdle()
            assertEquals(marks, kept)
            assertEquals(writes, store.writes)
        }

    @Test
    fun whatHappenedJustBeforeItWasTurnedOffGoesToo() =
        runTest {
            val counter = counter()
            counter.count(opened)
            counter.turn(isOn = false)
            testScheduler.advanceUntilIdle()
            assertNull(kept.counting)
        }

    @Test
    fun turnedOnAgainItCountsFromThenWithNoSecondFirst() =
        runTest {
            val counter = counter()
            counter.count(opened)
            counter.count(UsageEvent.TripLookedUp)
            counter.turn(isOn = false)
            counter.turn(isOn = true)
            assertNull(kept.counting)
            counter.count(UsageEvent.Used)
            testScheduler.advanceUntilIdle()
            assertEquals(1, counts.opens)
            assertEquals(0, counts.trips)
            assertNull(counts.firstDay)
            assertEquals(false, counts.isWeekFirst)
        }

    @Test
    fun theChoiceOutlivesTheAppAndIsOnFromTheStart() =
        runTest {
            val first = counter()
            assertNull(first.isOn.value)
            first.count(opened)
            testScheduler.advanceUntilIdle()
            assertEquals(true, first.isOn.value)
            first.turn(isOn = false)
            assertEquals(false, first.isOn.value)
            val second = counter()
            second.count(opened)
            testScheduler.advanceUntilIdle()
            assertEquals(false, second.isOn.value)
            assertNull(kept.counting)
        }

    @Test
    fun aFullPhoneStopsCountingAtOnceAndKeepsTheChoiceOnceThereIsRoom() =
        runTest {
            val counter = counter()
            counter.count(opened)
            testScheduler.advanceUntilIdle()
            store.isFull = true
            counter.turn(isOn = false)
            assertEquals(false, counter.isOn.value)
            counter.count(UsageEvent.TripLookedUp)
            testScheduler.advanceUntilIdle()
            store.isFull = false
            counter.count(UsageEvent.Left)
            testScheduler.advanceUntilIdle()
            assertTrue(kept.isOff)
            assertNull(kept.counting)
        }

    @Test
    fun countsThatCantBeReadStayTurnedOff() =
        runTest {
            store.text = """{"counting":"of another version","isOff":true}"""
            count(opened)
            assertEquals("""{"counting":"of another version","isOff":true}""", store.text)
        }

    @Test
    fun turnedOffBeforeWhatIsKeptCouldBeReadItHolds() =
        runTest {
            count(opened)
            val counter = counter()
            store.isUnreadable = true
            counter.turn(isOn = false)
            store.isUnreadable = false
            counter.count(UsageEvent.TripLookedUp)
            testScheduler.advanceUntilIdle()
            assertEquals(false, counter.isOn.value)
            assertTrue(kept.isOff)
            assertNull(kept.counting)
        }

    @Test
    fun turnedOnInALaterWeekThatWeekHasItsFirst() =
        runTest {
            val counter = counter()
            counter.count(opened)
            counter.turn(isOn = false)
            now += 7.days
            counter.turn(isOn = true)
            counter.count(UsageEvent.Used)
            testScheduler.advanceUntilIdle()
            assertTrue(counts.isWeekFirst)
        }

    @Test
    fun turnedOnBeforeWhatIsKeptCouldBeReadItIsKept() =
        runTest {
            counter().turn(isOn = false)
            store.isUnreadable = true
            counter().turn(isOn = true)
            assertEquals(false, kept.isOff)
        }
}
