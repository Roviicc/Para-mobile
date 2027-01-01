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
            viewModel.onSetOut()
            assertNull(viewModel.goal.value)
        }

    @Test
    fun aListRoundTheCommuterIsGoneBackToOnThem() =
        test { viewModel ->
            viewModel.openNear(near(isFromMiddle = false), way, listOf(board))
            runCurrent()
            assertTrue(viewModel.closeCards())
            assertFalse(viewModel.closeCards())
        }

    /** What is opened after the first, from any card, changes nothing of the way back. */
    @Test
    fun aListRoundTheMiddleIsGoneBackToWhereTheMapWas() =
        test { viewModel ->
            viewModel.onCameraRest(quiapo)
            viewModel.openNear(near(isFromMiddle = true), way, listOf(board))
            runCurrent()
            viewModel.onSetOut()
            viewModel.onCameraRest(cubao)
            viewModel.openNear(near(isFromMiddle = true), way, listOf(board))
            runCurrent()
            viewModel.onSetOut()
            assertFalse(viewModel.closeCards())
            assertEquals(quiapo, assertIs<CameraGoal.BackTo>(viewModel.goal.value).camera)
        }

    @Test
    fun whereTheMapRestsOnTheWayIsNoPlaceToListFrom() =
        test { viewModel ->
            viewModel.onCameraRest(quiapo)
            viewModel.openNear(near(isFromMiddle = true), way, listOf(board))
            runCurrent()
            viewModel.onSetOut()
            viewModel.onCameraRest(cubao)
            assertTrue(viewModel.isAway)
            viewModel.closeCards()
            viewModel.onCameraRest(cubao)
            assertTrue(viewModel.isAway)
            viewModel.onSetOut()
            viewModel.onCameraRest(quiapo)
            assertFalse(viewModel.isAway)
        }

    @Test
    fun aRouteClosedBeforeItsWalkIsKnownMovesNothing() =
        test { viewModel ->
            viewModel.openNear(near(isFromMiddle = false), way, listOf(board))
            viewModel.closeCards()
            runCurrent()
            assertNull(viewModel.goal.value)
        }
}
