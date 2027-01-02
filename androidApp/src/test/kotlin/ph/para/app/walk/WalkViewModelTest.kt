package ph.para.app.walk

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import ph.para.app.direction
import ph.para.shared.domain.NearWay
import ph.para.shared.domain.haversine
import ph.para.shared.model.Direction
import ph.para.shared.model.Hotspot
import ph.para.shared.model.HotspotKind
import ph.para.shared.model.Line
import ph.para.shared.model.LngLat
import ph.para.shared.model.PublishedMap
import ph.para.shared.model.WalkWay
import ph.para.shared.model.WayFacts
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A jeep runs east along 14.61° N and back west, and the commuter stands 220 m north of it. */
@OptIn(ExperimentalCoroutinesApi::class)
class WalkViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val west = LngLat(120.985, 14.61)
    private val east = LngLat(120.999, 14.61)
    private val start = LngLat(120.99, 14.612)
    private val there = direction("there", Line(listOf(west, east)))
    private val back = direction("back", Line(listOf(east, west))).copy(reversed = true)
    private val other =
        there.copy(id = "other", routeId = "another", route = there.route.copy(id = "another"))
    private val board =
        Hotspot(
            id = "board",
            name = "Cubao",
            informal = null,
            aliases = emptyList(),
            kind = HotspotKind.Hintuan,
            point = LngLat(120.989, 14.61),
            area = null,
            note = null,
            createdAt = "",
        )
    private val map =
        PublishedMap(
            publishedAt = "",
            license = null,
            attribution = null,
            directions = listOf(there, back, other),
            hotspots = listOf(board),
            links = emptyList(),
            skipped = 0,
        )
    private val way = NearWay(there, board, board, distanceM = 220.0, rideM = 0.0)

    @BeforeTest
    fun useTheTestsClock() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun putMainBack() = Dispatchers.resetMain()

    private fun test(block: suspend TestScope.(WalkViewModel) -> Unit) =
        runTest(dispatcher) {
            val viewModel = WalkViewModel(dispatcher)
            backgroundScope.launch { viewModel.walk.collect {} }
            block(viewModel)
        }

    private fun WalkViewModel.trip(direction: Direction?) = show(isTrip = true, direction, map)

    private fun TestScope.walkOf(viewModel: WalkViewModel): DrawnWalk? {
        advanceUntilIdle()
        return viewModel.walk.value
    }

    private fun street(
        vararg points: LngLat,
        roadClass: String = "minor",
    ) = WalkWay(listOf(points.toList()), WayFacts(wayClass = roadClass))

    /** Down to the jeep's road by a street 110 m to the west, and along it. */
    private val roundTheBlock =
        listOf(
            street(
                LngLat(120.991, 14.612),
                LngLat(120.989, 14.612),
                LngLat(120.989, 14.61),
                LngLat(120.991, 14.61),
            ),
        )

    @Test
    fun theWalkIsTheStraightLineUntilTheStreetsAreIn() =
        test { viewModel ->
            viewModel.open(start, way)
            viewModel.trip(there)
            val walk = assertNotNull(walkOf(viewModel))
            assertEquals(listOf(start, walk.ends.end), walk.line)
            assertFalse(walk.isStraight, "not lighter before the streets gave none")
            assertFalse(walk.hasLooked)
        }

    @Test
    fun thenItGoesAlongTheStreetsAtTheirLength() =
        test { viewModel ->
            viewModel.open(start, way)
            viewModel.trip(there)
            val ends = assertNotNull(walkOf(viewModel)).ends
            viewModel.onStreets(ends) { roundTheBlock }
            val walk = assertNotNull(walkOf(viewModel))
            assertTrue(walk.hasLooked)
            assertFalse(walk.isStraight)
            assertTrue(walk.line.size > 2)
            assertTrue(walk.metres > haversine(start, ends.end) + 150, "${walk.metres} m")
        }

    @Test
    fun withATrunkRoadAloneItStaysTheStraightLineAndLighter() =
        test { viewModel ->
            viewModel.open(start, way)
            viewModel.trip(there)
            val ends = assertNotNull(walkOf(viewModel)).ends
            viewModel.onStreets(ends) { listOf(street(start, ends.end, roadClass = "trunk")) }
            val walk = assertNotNull(walkOf(viewModel))
            assertTrue(walk.hasLooked)
            assertTrue(walk.isStraight)
            assertEquals(listOf(start, ends.end), walk.line)
        }

    @Test
    fun viceVersaIsWalkedToAcrossTheRoadAndLookedForAnew() =
        test { viewModel ->
            viewModel.open(start, way)
            viewModel.trip(there)
            val eastbound = assertNotNull(walkOf(viewModel)).ends
            viewModel.onStreets(eastbound) { roundTheBlock }
            advanceUntilIdle()
            viewModel.trip(back)
            val walk = assertNotNull(walkOf(viewModel))
            assertEquals(12.0, haversine(eastbound.end, walk.ends.end), absoluteTolerance = 0.1)
            assertTrue(walk.ends.end.lat > eastbound.end.lat, "westbound boards on the north side")
            assertFalse(walk.hasLooked)
        }

    /** Streets that were read for the walk before say nothing of the one there is now. */
    @Test
    fun anAnswerForAnotherWalkIsNotTaken() =
        test { viewModel ->
            viewModel.open(start, way)
            viewModel.trip(there)
            val eastbound = assertNotNull(walkOf(viewModel)).ends
            viewModel.trip(back)
            viewModel.onStreets(eastbound) { roundTheBlock }
            assertFalse(assertNotNull(walkOf(viewModel)).hasLooked)
        }

    /** The full line comes in after the overview, and runs through the same place. */
    @Test
    fun aFullLineBoardedAtTheSamePointKeepsTheWalk() =
        test { viewModel ->
            viewModel.open(start, way)
            viewModel.trip(there)
            val ends = assertNotNull(walkOf(viewModel)).ends
            viewModel.onStreets(ends) { roundTheBlock }
            advanceUntilIdle()
            viewModel.trip(there.copy(metres = 1500.0))
            assertTrue(assertNotNull(walkOf(viewModel)).hasLooked)
        }

    @Test
    fun aTripOpenedAnyOtherWayHasNoWalk() =
        test { viewModel ->
            viewModel.trip(there)
            assertNull(walkOf(viewModel))
        }

    @Test
    fun anotherRouteLetsItGoForGood() =
        test { viewModel ->
            viewModel.open(start, way)
            viewModel.trip(there)
            advanceUntilIdle()
            viewModel.trip(other)
            assertNull(walkOf(viewModel))
            viewModel.trip(there)
            assertNull(walkOf(viewModel))
        }

    @Test
    fun aClosedTripLetsItGo() =
        test { viewModel ->
            viewModel.open(start, way)
            viewModel.trip(there)
            advanceUntilIdle()
            viewModel.show(isTrip = false, direction = null, map)
            assertNull(walkOf(viewModel))
            viewModel.trip(there)
            assertNull(walkOf(viewModel))
        }

    /** A newer map is being read, and doesn't have the trip's direction for a moment. */
    @Test
    fun aTripTheMapDoesNotHaveYetKeepsIt() =
        test { viewModel ->
            viewModel.open(start, way)
            viewModel.trip(there)
            advanceUntilIdle()
            viewModel.trip(null)
            assertNull(walkOf(viewModel))
            viewModel.trip(there)
            assertNotNull(walkOf(viewModel))
        }
}
