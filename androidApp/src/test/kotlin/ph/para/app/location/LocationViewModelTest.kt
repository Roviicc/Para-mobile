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

    private val dispatcher = StandardTestDispatcher()

    @BeforeTest
    fun useTheTestsClock() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun putMainBack() = Dispatchers.resetMain()

    private fun test(block: suspend TestScope.() -> Unit) = runTest(dispatcher) { block() }

    /** Listens as the screen does, until the job is cancelled. */
    private fun TestScope.show(viewModel: LocationViewModel): Job =
        backgroundScope.launch { viewModel.state.collect {} }.also { runCurrent() }

    @Test
    fun nothingIsReadUntilTheCommuterAsks() =
        test {
            val phone = FakePhone(hasPermission = true)
            val viewModel = LocationViewModel(phone)
            show(viewModel)
            assertFalse(phone.isRead)
            assertEquals(LocationState.NotAsked, viewModel.state.value)
        }

    @Test
    fun askingFindsThemAndTheMapFollowsUntilMovedByHand() =
        test {
            val phone = FakePhone(hasPermission = true)
            val viewModel = LocationViewModel(phone)
            show(viewModel)
            assertTrue(viewModel.locate())
            runCurrent()
            assertEquals(LocationState.Looking, viewModel.state.value)
            phone.says.emit(LocationUpdate.At(CUBAO, accuracyM = 8f))
            runCurrent()
            assertEquals(LocationState.At(CUBAO, accuracyM = 8f), viewModel.state.value)
            assertTrue(viewModel.isFollowing.value)

            viewModel.onMapMoveByHand()
            assertFalse(viewModel.isFollowing.value)
            assertEquals(LocationState.At(CUBAO, accuracyM = 8f), viewModel.state.value)
        }

    @Test
    fun aNoIsRespectedAndCanBecomeAYes() =
        test {
            val phone = FakePhone(hasPermission = false)
            val viewModel = LocationViewModel(phone)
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
            val viewModel = LocationViewModel(phone)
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
            val viewModel = LocationViewModel(phone)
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
            val viewModel = LocationViewModel(phone)
            val screen = show(viewModel)
            viewModel.locate()
            runCurrent()
            assertTrue(phone.isRead)
            screen.cancel()
            runCurrent()
            assertFalse(phone.isRead)
        }

    @Test
    fun aPointIsInNoText() {
        assertFalse("121" in LocationState.At(CUBAO, accuracyM = 8f).toString())
        assertFalse("121" in LocationUpdate.At(CUBAO, accuracyM = 8f).toString())
    }
}
