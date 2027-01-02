package ph.para.app.location

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import ph.para.shared.model.LngLat
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private val CUBAO = LngLat(lng = 121.05, lat = 14.62)

@OptIn(ExperimentalCoroutinesApi::class)
class LocationViewModelTest {
    private class FakePhone(
        var hasPermission: Boolean,
    ) : LocationSource {
        val says = MutableSharedFlow<LocationUpdate>()
        val isRead get() = says.subscriptionCount.value > 0

        override fun isAllowed() = hasPermission

        override fun updates(): Flow<LocationUpdate> = says
    }

    private class FakeCompass : HeadingSource {
        val says = MutableSharedFlow<Float>()
        val isRead get() = says.subscriptionCount.value > 0

        override fun headings(): Flow<Float> = says
    }

    private val compass = FakeCompass()
    private val dispatcher = StandardTestDispatcher()

    @BeforeTest
    fun useTheTestsClock() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun putMainBack() = Dispatchers.resetMain()

    private fun test(block: suspend TestScope.() -> Unit) = runTest(dispatcher) { block() }

    /** Listens as the screen does, until the job is cancelled. */
    private fun TestScope.show(viewModel: LocationViewModel): Job =
        backgroundScope
            .launch {
                launch { viewModel.heading.collect {} }
                viewModel.state.collect {}
            }.also { runCurrent() }

    /** Found, with the map on them. */
    private suspend fun TestScope.find(
        phone: FakePhone,
        viewModel: LocationViewModel,
    ) {
        viewModel.locate()
        runCurrent()
        phone.says.emit(LocationUpdate.At(CUBAO, accuracyM = 8f))
        runCurrent()
    }

    private suspend fun TestScope.face(heading: Float) {
        compass.says.emit(heading)
        runCurrent()
    }

    @Test
    fun nothingIsReadUntilTheCommuterAsks() =
        test {
            val phone = FakePhone(hasPermission = true)
            val viewModel = LocationViewModel(phone, compass, dispatcher)
            show(viewModel)
            assertFalse(phone.isRead)
            assertEquals(LocationState.NotAsked, viewModel.state.value)
        }

    @Test
    fun askingFindsThemAndTheMapFollowsUntilMovedByHand() =
        test {
            val phone = FakePhone(hasPermission = true)
            val viewModel = LocationViewModel(phone, compass, dispatcher)
            show(viewModel)
            assertTrue(viewModel.locate())
            runCurrent()
            assertEquals(LocationState.Looking, viewModel.state.value)
            phone.says.emit(LocationUpdate.At(CUBAO, accuracyM = 8f))
            runCurrent()
            assertEquals(LocationState.At(CUBAO, accuracyM = 8f), viewModel.state.value)
            assertEquals(MapFollow.NorthUp, viewModel.follow.value)

            viewModel.letGo()
            assertEquals(MapFollow.Away, viewModel.follow.value)
            assertEquals(LocationState.At(CUBAO, accuracyM = 8f), viewModel.state.value)
        }

    @Test
    fun aNoIsRespectedAndCanBecomeAYes() =
        test {
            val phone = FakePhone(hasPermission = false)
            val viewModel = LocationViewModel(phone, compass, dispatcher)
            show(viewModel)
            assertFalse(viewModel.locate())
            viewModel.onPermissionAnswer()
            runCurrent()
            assertEquals(LocationState.Refused, viewModel.state.value)
            assertFalse(phone.isRead)

            phone.hasPermission = true
            assertTrue(viewModel.locate())
            runCurrent()
            assertEquals(LocationState.Looking, viewModel.state.value)
        }

    @Test
    fun aYesInThePhonesSettingsTakesBackTheWordsOfTheNo() =
        test {
            val phone = FakePhone(hasPermission = false)
            val viewModel = LocationViewModel(phone, compass, dispatcher)
            val screen = show(viewModel)
            viewModel.onPermissionAnswer()
            runCurrent()
            screen.cancel()
            runCurrent()
            phone.hasPermission = true
            show(viewModel)
            assertEquals(LocationState.NotAsked, viewModel.state.value)
            assertFalse(phone.isRead)
        }

    @Test
    fun aPhoneWithLocationOffSaysSo() =
        test {
            val phone = FakePhone(hasPermission = true)
            val viewModel = LocationViewModel(phone, compass, dispatcher)
            show(viewModel)
            viewModel.locate()
            runCurrent()
            phone.says.emit(LocationUpdate.TurnedOff)
            runCurrent()
            assertEquals(LocationState.TurnedOff, viewModel.state.value)
            phone.says.emit(LocationUpdate.TurnedOn)
            runCurrent()
            assertEquals(LocationState.Looking, viewModel.state.value)
        }

    @Test
    fun leavingTheAppStopsTheReading() =
        test {
            val phone = FakePhone(hasPermission = true)
            val viewModel = LocationViewModel(phone, compass, dispatcher)
            val screen = show(viewModel)
            viewModel.locate()
            runCurrent()
            assertTrue(phone.isRead)
            screen.cancel()
            runCurrent()
            assertFalse(phone.isRead)
        }

    @Test
    fun theCompassIsReadOnceTheyAreFoundAndStopsWithTheApp() =
        test {
            val phone = FakePhone(hasPermission = true)
            val viewModel = LocationViewModel(phone, compass, dispatcher)
            val screen = show(viewModel)
            viewModel.locate()
            runCurrent()
            assertFalse(compass.isRead)
            find(phone, viewModel)
            assertTrue(compass.isRead)
            assertNull(viewModel.heading.value)
            face(60f)
            assertEquals(60f, viewModel.heading.value)

            screen.cancel()
            runCurrent()
            assertFalse(compass.isRead)
        }

    @Test
    fun eachTapMovesTheMapOnAndAFingerLetsGoOfIt() =
        test {
            val phone = FakePhone(hasPermission = true)
            val viewModel = LocationViewModel(phone, compass, dispatcher)
            show(viewModel)
            find(phone, viewModel)
            face(60f)
            viewModel.letGo()
            listOf(
                MapFollow.NorthUp,
                MapFollow.Facing,
                MapFollow.NorthUp,
                MapFollow.Facing,
            ).forEach {
                assertTrue(viewModel.moveOn())
                assertEquals(it, viewModel.follow.value)
            }
            viewModel.letGo()
            assertEquals(MapFollow.Away, viewModel.follow.value)
            viewModel.moveOn()
            assertEquals(MapFollow.NorthUp, viewModel.follow.value)
        }

    @Test
    fun withNoHeadingATapOnlyBringsTheMapBack() =
        test {
            val phone = FakePhone(hasPermission = true)
            val viewModel = LocationViewModel(phone, compass, dispatcher)
            show(viewModel)
            find(phone, viewModel)
            viewModel.moveOn()
            assertEquals(MapFollow.NorthUp, viewModel.follow.value)
            assertEquals(2, viewModel.asks.value)
        }

    @Test
    fun whoeverElseFindsThemNeverTurnsTheMap() =
        test {
            val phone = FakePhone(hasPermission = true)
            val viewModel = LocationViewModel(phone, compass, dispatcher)
            show(viewModel)
            find(phone, viewModel)
            face(60f)
            viewModel.locate()
            assertEquals(MapFollow.NorthUp, viewModel.follow.value)
        }

    @Test
    fun theCompassRestsWhileNothingShowsIt() =
        test {
            val phone = FakePhone(hasPermission = true)
            val viewModel = LocationViewModel(phone, compass, dispatcher)
            show(viewModel)
            find(phone, viewModel)
            viewModel.onDotInSight(true)
            face(60f)
            viewModel.letGo()
            runCurrent()
            assertEquals(60f, viewModel.heading.value)

            // The map was moved so far that the dot and its beam are off the screen.
            viewModel.onDotInSight(false)
            runCurrent()
            assertFalse(compass.isRead)
            assertNull(viewModel.heading.value)

            viewModel.onDotInSight(true)
            runCurrent()
            assertTrue(compass.isRead)
        }

    @Test
    fun withNoAnimationsTheHeadingGoesInSteps() =
        test {
            val phone = FakePhone(hasPermission = true)
            val viewModel = LocationViewModel(phone, compass, dispatcher)
            show(viewModel)
            find(phone, viewModel)
            viewModel.onStillness(true)
            face(60f)
            face(70f)
            assertEquals(60f, viewModel.heading.value)
            face(76f)
            assertEquals(76f, viewModel.heading.value)
        }

    @Test
    fun aPointIsInNoText() {
        assertFalse("121" in LocationState.At(CUBAO, accuracyM = 8f).toString())
        assertFalse("121" in LocationUpdate.At(CUBAO, accuracyM = 8f).toString())
    }
}
