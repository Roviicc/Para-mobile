package ph.para.app.map

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import ph.para.app.direction
import ph.para.app.near.NearRoutes
import ph.para.shared.domain.NearWay
import ph.para.shared.model.Hotspot
import ph.para.shared.model.HotspotKind
import ph.para.shared.model.LngLat
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class MapCameraViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val quiapo = MapCamera.closeTo(LngLat(120.98, 14.6))
    private val cubao = MapCamera.closeTo(LngLat(121.05, 14.62))
    private val start = LngLat(121.0, 14.6)
    private val board =
        Hotspot(
            id = "board",
            name = "Cubao",
            informal = null,
            aliases = emptyList(),
            kind = HotspotKind.Hintuan,
            point = LngLat(121.001, 14.601),
            area = null,
            note = null,
            createdAt = "",
        )
    private val way =
        NearWay(direction("a", line = null), board, board, distanceM = 50.0, rideM = 0.0)

    private fun near(isFromMiddle: Boolean) = NearRoutes(isFromMiddle = isFromMiddle, at = start)

    @BeforeTest
    fun useTheTestsClock() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun putMainBack() = Dispatchers.resetMain()

    private fun test(block: suspend TestScope.(MapCameraViewModel) -> Unit) =
        runTest(dispatcher) { block(MapCameraViewModel(dispatcher)) }

    @Test
    fun aMapAlreadyOpenIsNotOpenedAgainElsewhere() =
        test { viewModel ->
            viewModel.openAt(quiapo)
            viewModel.onCameraRest(cubao)
            viewModel.openAt(quiapo)
            assertEquals(cubao, viewModel.camera.value)
        }

    @Test
    fun aRouteNearTakesTheMapToTheWalkToIt() =
        test { viewModel ->
            viewModel.openNear(near(isFromMiddle = false), way, listOf(board))
            runCurrent()
            val goal = assertIs<CameraGoal.TakeIn>(viewModel.goal.value)
            assertEquals(listOf(start, board.point), goal.points)
            // Once: a phone that is turned goes there no second time.
            viewModel.setOut()
            assertNull(viewModel.goal.value)
        }

    /** What is in sight says nothing of the walk's streets before the map has set out for them. */
    @Test
    fun theMapIsOnItsWayFromTheTapUntilItSetsOut() =
        test { viewModel ->
            assertFalse(viewModel.isOnItsWay.value)
            viewModel.openNear(near(isFromMiddle = false), way, listOf(board))
            assertTrue(viewModel.isOnItsWay.value)
            runCurrent()
            assertTrue(viewModel.isOnItsWay.value)
            viewModel.setOut()
            assertFalse(viewModel.isOnItsWay.value)
            viewModel.openNear(near(isFromMiddle = false), way, listOf(board))
            viewModel.closeCards()
            assertFalse(viewModel.isOnItsWay.value)
        }

    private fun MapCameraViewModel.setOut() = goal.value?.let(::onSetOut)

    /** Back where the list was measured from, as close as the map was. */
    private val listed = quiapo.copy(middle = start)

    private fun TestScope.openFromTheMiddle(viewModel: MapCameraViewModel) {
        viewModel.openNear(near(isFromMiddle = true), way, listOf(board))
        runCurrent()
        viewModel.setOut()
    }

    private fun MapCameraViewModel.backTo() = assertIs<CameraGoal.BackTo>(goal.value).camera

    @Test
    fun aListRoundTheCommuterIsGoneBackToOnThem() =
        test { viewModel ->
            viewModel.openNear(near(isFromMiddle = false), way, listOf(board))
            // Closed before the map set out for the walk, which it then no longer does.
            runCurrent()
            viewModel.closeCards()
            assertEquals(CameraGoal.Commuter, viewModel.goal.value)
            assertTrue(viewModel.isAway)
            viewModel.onTakenElsewhere()
            assertNull(viewModel.goal.value)
            assertFalse(viewModel.isAway)
        }

    /** What is opened after the first, from any card, changes nothing of the way back. */
    @Test
    fun aListRoundTheMiddleIsGoneBackToWhereTheMapWas() =
        test { viewModel ->
            viewModel.onCameraRest(quiapo)
            openFromTheMiddle(viewModel)
            viewModel.onCameraRest(cubao)
            openFromTheMiddle(viewModel)
            viewModel.closeCards()
            assertEquals(listed, viewModel.backTo())
        }

    @Test
    fun oneOpenedOnTheWayBackGoesBackToTheSamePlace() =
        test { viewModel ->
            viewModel.onCameraRest(quiapo)
            openFromTheMiddle(viewModel)
            viewModel.onCameraRest(cubao)
            viewModel.closeCards()
            viewModel.setOut()
            openFromTheMiddle(viewModel)
            viewModel.closeCards()
            assertEquals(listed, viewModel.backTo())
        }

    @Test
    fun whereTheMapRestsOnTheWayIsNoPlaceToListFrom() =
        test { viewModel ->
            viewModel.onCameraRest(quiapo)
            openFromTheMiddle(viewModel)
            viewModel.onCameraRest(cubao)
            assertTrue(viewModel.isAway)
            viewModel.closeCards()
            viewModel.setOut()
            // A move cut short rests too, and is not there yet.
            viewModel.onCameraRest(cubao)
            assertTrue(viewModel.isAway)
            viewModel.onCameraRest(listed)
            assertFalse(viewModel.isAway)
        }

    @Test
    fun aMapTakenElsewhereOnItsWayBackIsTheCommutersAgain() =
        test { viewModel ->
            viewModel.onCameraRest(quiapo)
            openFromTheMiddle(viewModel)
            // With the card still open, it goes back all the same.
            viewModel.onTakenElsewhere()
            assertTrue(viewModel.isAway)
            viewModel.closeCards()
            viewModel.onTakenElsewhere()
            assertFalse(viewModel.isAway)
            assertNull(viewModel.goal.value)
        }

    @Test
    fun whoAskedWhereTheyAreMeanwhileIsGoneBackTo() =
        test { viewModel ->
            viewModel.onCameraRest(quiapo)
            openFromTheMiddle(viewModel)
            viewModel.onFollowing()
            viewModel.closeCards()
            assertEquals(CameraGoal.Commuter, viewModel.goal.value)
        }

    @Test
    fun aMapKeptOnTheCommuterIsNotAway() =
        test { viewModel ->
            viewModel.onFollowing()
            assertFalse(viewModel.isAway)
        }

    @Test
    fun aPhoneTurnedOnTheWayBackGoesOnWithIt() =
        test { viewModel ->
            viewModel.onCameraRest(quiapo)
            openFromTheMiddle(viewModel)
            viewModel.closeCards()
            viewModel.setOut()
            viewModel.closeCards()
            assertEquals(listed, viewModel.backTo())
        }

    @Test
    fun aRouteClosedBeforeItsWalkIsKnownDoesNotGoThere() =
        test { viewModel ->
            viewModel.openNear(near(isFromMiddle = false), way, listOf(board))
            viewModel.closeCards()
            runCurrent()
            assertEquals(CameraGoal.Commuter, viewModel.goal.value)
        }
}
