package ph.para.app.usage

import androidx.lifecycle.SavedStateHandle
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.test.testTimeSource
import ph.para.app.MemoryStore
import ph.para.app.direction
import ph.para.app.shell.Destination
import ph.para.app.shell.ShellViewModel
import ph.para.shared.data.PublishedMapSource
import ph.para.shared.model.UsageEvent
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

private val READ = UsageEvent.TripLookedUp
private val CLOSED_EARLY = UsageEvent.TripClosedEarly

@OptIn(ExperimentalCoroutinesApi::class)
class TripWatchTest {
    private val dispatcher = StandardTestDispatcher()
    private val events = mutableListOf<UsageEvent>()
    private val isInFront = MutableStateFlow(true)
    private val trip = Destination.Route("a")
    private val other = Destination.Route("b")

    @BeforeTest
    fun useTheTestsClock() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun putMainBack() = Dispatchers.resetMain()

    private inner class App(
        private val test: TestScope,
        savedState: SavedStateHandle = SavedStateHandle(),
    ) {
        val watch = TripWatch(events::add, test.backgroundScope, isInFront, test.testTimeSource)
        val shell =
            ShellViewModel(
                savedState,
                PublishedMapSource(HttpClient(MockEngine { respond("") }), MemoryStore()),
                watch,
            )

        fun pass(millis: Long) {
            test.advanceTimeBy(millis)
            test.runCurrent()
        }

        /** The card of the open trip is up for so long. */
        fun read(millis: Long) {
            watch.onDrawn(true)
            test.runCurrent()
            pass(millis)
        }
    }

    private fun test(block: App.() -> Unit) = runTest(dispatcher) { App(this).block() }

    @Test
    fun aTripIsReadAfterTwoSecondsAndNotBefore() =
        test {
            shell.open(trip)
            read(1_900)
            shell.back()
            assertEquals(listOf<UsageEvent>(CLOSED_EARLY), events)
            shell.open(trip)
            read(2_100)
            shell.back()
            assertEquals(listOf(CLOSED_EARLY, READ), events)
        }

    @Test
    fun theTimeStartsWhenTheTripIsDrawn() =
        test {
            shell.open(trip)
            pass(10_000)
            read(1_900)
            assertEquals(emptyList(), events)
            read(200)
            assertEquals(listOf<UsageEvent>(READ), events)
        }

    @Test
    fun oneClosedBeforeItWasDrawnWasClosedEarly() =
        test {
            shell.open(trip)
            pass(10_000)
            shell.back()
            assertEquals(listOf<UsageEvent>(CLOSED_EARLY), events)
        }

    @Test
    fun theTimeStopsWhileTheAppIsAway() =
        test {
            shell.open(trip)
            read(1_500)
            isInFront.value = false
            pass(60_000)
            isInFront.value = true
            pass(400)
            assertEquals(emptyList(), events)
            pass(200)
            assertEquals(listOf<UsageEvent>(READ), events)
        }

    @Test
    fun turnedRoundItIsTheSameTrip() =
        test {
            shell.open(trip)
            read(2_100)
            shell.turnTo(other)
            read(5_000)
            assertEquals(listOf<UsageEvent>(READ), events)
        }

    @Test
    fun turnedRoundBeforeItWasReadItGoesOn() =
        test {
            shell.open(trip)
            read(1_500)
            shell.turnTo(other)
            watch.onDrawn(false)
            pass(300)
            read(600)
            assertEquals(listOf<UsageEvent>(READ), events)
        }

    @Test
    fun backToTheTripUnderAnotherDoesNotCountItAgain() =
        test {
            shell.open(trip)
            read(2_100)
            shell.open(other)
            read(2_100)
            shell.back()
            read(5_000)
            shell.back()
            assertEquals(listOf<UsageEvent>(READ, READ), events)
        }

    @Test
    fun aTripOpenedOverAnUnreadOneClosesItEarly() =
        test {
            shell.openTapped(listOf(direction("a", line = null)))
            read(500)
            shell.open(other)
            read(2_100)
            assertEquals(listOf(CLOSED_EARLY, READ), events)
        }

    @Test
    fun aTapThatLeavesTheTripClosesItEarly() =
        test {
            shell.open(trip)
            shell.openTapped(emptyList())
            shell.open(trip)
            shell.open(Destination.Place("h"))
            assertEquals(listOf<UsageEvent>(CLOSED_EARLY, CLOSED_EARLY), events)
        }

    @Test
    fun aTripPutBackByAndroidIsNotCounted() =
        runTest(dispatcher) {
            val savedState = SavedStateHandle()
            App(this, savedState).shell.open(trip)
            events.clear()
            App(this, savedState).run {
                assertEquals(trip, shell.destination.value)
                read(5_000)
                shell.back()
            }
            assertEquals(emptyList(), events)
        }

    @Test
    fun aTurnedPhoneDrawsTheTripAnewAndCountsItOnce() =
        test {
            shell.open(trip)
            read(2_100)
            watch.onDrawn(false)
            read(5_000)
            assertEquals(listOf<UsageEvent>(READ), events)
        }
}
