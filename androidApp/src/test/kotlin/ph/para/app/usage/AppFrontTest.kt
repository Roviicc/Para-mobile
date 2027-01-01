package ph.para.app.usage

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import ph.para.shared.model.ManilaDay
import ph.para.shared.model.MapLoad
import ph.para.shared.model.UsageEvent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class AppFrontTest {
    private val events = mutableListOf<UsageEvent>()
    private var day = ManilaDay("2027-02-01")
    private val opens get() = events.filterIsInstance<UsageEvent.Opened>()
    private val loads get() = events.filterIsInstance<UsageEvent.MapTimed>().map { it.load }

    private fun TestScope.pass(time: Duration) {
        advanceTimeBy(time)
        runCurrent()
    }

    private class Started(
        val front: AppFront,
        val mapLoad: MapLoadWatch,
    )

    private fun TestScope.start(
        startedAt: Duration = Duration.ZERO,
        leftBefore: Duration? = null,
    ): Started {
        val mapLoad = MapLoadWatch(events::add, backgroundScope, startedAt, sinceStart())
        val front = AppFront(events::add, mapLoad, sinceStart(), today = { day })
        front.onStart(leftBefore)
        runCurrent()
        return Started(front, mapLoad)
    }

    @Test
    fun halfAnHourAwayMakesANewOpen() =
        runTest {
            val front = start().front
            for (away in listOf(29.minutes, 30.minutes)) {
                front.onStop()
                pass(away)
                front.onStart(leftBefore = null)
            }
            assertEquals(
                listOf(
                    UsageEvent.Opened(isNewOpen = true, isFreshStart = true),
                    UsageEvent.Opened(isNewOpen = false, isFreshStart = false),
                    UsageEvent.Opened(isNewOpen = true, isFreshStart = false),
                ),
                opens,
            )
            assertEquals(2, front.openNumber)
        }

    @Test
    fun aTurnedPhoneIsNoOpen() =
        runTest {
            start().front.onStart(leftBefore = null)
            assertEquals(1, opens.size)
        }

    @Test
    fun anAppAndroidEndedAndPutBackSoonIsTheSameOpen() =
        runTest {
            pass(2.hours)
            start(leftBefore = 2.hours - 5.minutes)
            start(leftBefore = 1.hours)
            assertEquals(listOf(false, true), opens.map { it.isNewOpen })
        }

    @Test
    fun theMapIsTimedFromTheAppsStart() =
        runTest {
            pass(1.seconds)
            val app = start(startedAt = Duration.ZERO)
            pass(2.seconds)
            app.mapLoad.onDrawn()
            runCurrent()
            assertEquals(listOf<MapLoad?>(MapLoad.Within4), loads)
            pass(1.minutes)
            assertEquals(1, loads.size)
        }

    @Test
    fun anAppStartedForBackgroundWorkIsTimedFromItsOpening() =
        runTest {
            pass(10.minutes)
            val app = start(startedAt = Duration.ZERO)
            pass(1.seconds)
            app.mapLoad.onDrawn()
            runCurrent()
            assertEquals(listOf<MapLoad?>(MapLoad.Within2), loads)
        }

    @Test
    fun aMapNotDrawnInHalfAMinuteIsNone() =
        runTest {
            start()
            pass(29.seconds)
            assertEquals(emptyList(), loads)
            pass(1.seconds)
            assertEquals(listOf<MapLoad?>(MapLoad.NotDrawn), loads)
        }

    @Test
    fun aMapLeftUndrawnCountsFromFourSeconds() =
        runTest {
            for (after in listOf(3.seconds, 4.seconds)) {
                val now = sinceStart()
                val front = start(startedAt = now()).front
                pass(after)
                front.onStop()
                runCurrent()
            }
            assertEquals(listOf(null, MapLoad.NotDrawn), loads)
        }

    @Test
    fun aShortAbsenceOverMidnightBeginsAnotherOpensLists() =
        runTest {
            val front = start().front
            front.onStop()
            day = ManilaDay("2027-02-02")
            front.onStart(leftBefore = null)
            assertEquals(2, front.openNumber)
        }

    @Test
    fun aListFromWhereTheyWereBeforeDecidesNothing() =
        runTest {
            val front = start().front
            val none = NoneNearWatch(events::add, backgroundScope, front, testTimeSource)
            none.onList(isEmpty = true)
            none.onPlaceLost()
            pass(5.seconds)
            none.onList(isEmpty = false)
            pass(5.seconds)
            assertEquals(0, events.count { it == UsageEvent.NoneNear })
            // Decided, it stays so for the open.
            none.onPlaceLost()
            none.onList(isEmpty = true)
            pass(5.seconds)
            assertEquals(0, events.count { it == UsageEvent.NoneNear })
        }

    @Test
    fun aListOfRoutesIsSeenAfterTwoSecondsInSight() =
        runTest {
            val front = start().front
            val lists =
                RouteListWatch(events::add, backgroundScope, front.isInFront, testTimeSource)
            lists.onShow()
            pass(1.seconds)
            lists.onHide()
            lists.onShow()
            pass(1.seconds)
            assertEquals(0, events.count { it == UsageEvent.RoutesSeen })
            pass(1.seconds)
            assertEquals(1, events.count { it == UsageEvent.RoutesSeen })
        }

    @Test
    fun theOpensFirstListHasTwoSecondsToFindARoute() =
        runTest {
            val front = start().front
            val none = NoneNearWatch(events::add, backgroundScope, front, testTimeSource)
            val told = { events.count { it == UsageEvent.NoneNear } }
            none.onList(isEmpty = true)
            pass(1.seconds)
            none.onList(isEmpty = false)
            pass(5.seconds)
            none.onList(isEmpty = true)
            pass(5.seconds)
            assertEquals(0, told())
            front.onStop()
            pass(1.hours)
            front.onStart(leftBefore = null)
            none.onList(isEmpty = true)
            pass(3.seconds)
            assertEquals(1, told())
        }
}
