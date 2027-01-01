package ph.para.app.near

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.test.testTimeSource
import ph.para.app.direction
import ph.para.app.published.TodaysFares
import ph.para.app.usage.NoneNearWatch
import ph.para.app.usage.openedFront
import ph.para.shared.domain.Fares
import ph.para.shared.domain.ModePick
import ph.para.shared.domain.NoFareTables
import ph.para.shared.model.Hotspot
import ph.para.shared.model.HotspotKind
import ph.para.shared.model.HotspotLink
import ph.para.shared.model.Line
import ph.para.shared.model.LngLat
import ph.para.shared.model.PublishedMap
import ph.para.shared.model.UsageEvent
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class NearViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val stop = LngLat(121.0, 14.6)
    private val fares = TodaysFares(Fares(NoFareTables), date = "2027-01-01")
    private val farAway = LngLat(121.2, 14.9)
    private val map =
        PublishedMap(
            publishedAt = "",
            license = null,
            attribution = null,
            directions = listOf(direction("d", Line(listOf(stop, LngLat(121.1, 14.5))))),
            hotspots = listOf(hotspot()),
            links = listOf(HotspotLink("d", "h", sequence = 0.0)),
            skipped = 0,
        )

    private fun hotspot() =
        Hotspot(
            id = "h",
            name = "Cubao",
            informal = null,
            aliases = emptyList(),
            kind = HotspotKind.Hintuan,
            point = stop,
            area = null,
            note = null,
            createdAt = "",
        )

    private val events = mutableListOf<UsageEvent>()

    private fun test(block: suspend TestScope.(NearViewModel) -> Unit) =
        runTest(dispatcher) {
            val front = openedFront(backgroundScope, events)
            val noneNear = NoneNearWatch(events::add, backgroundScope, front, testTimeSource)
            val viewModel = NearViewModel(noneNear, dispatcher)
            viewModel.show(map, fares, emptySet())
            backgroundScope.launch { viewModel.near.collect {} }
            block(viewModel)
        }

    private fun TestScope.routesOf(viewModel: NearViewModel): List<String> {
        advanceUntilIdle()
        return viewModel.near.value.cards
            .map { it.routeId }
    }

    @BeforeTest
    fun useTheTestsClock() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun putMainBack() = Dispatchers.resetMain()

    @Test
    fun withLocationOffAndTheMapNeverMovedNothingIsNear() =
        test { viewModel ->
            viewModel.onMapRest(stop)
            assertEquals(emptyList(), routesOf(viewModel))
        }

    @Test
    fun theRoutesNearTheCommuterAreTheirs() =
        test { viewModel ->
            viewModel.onCommuter(stop, isFollowing = true)
            assertEquals(listOf("route"), routesOf(viewModel))
            assertEquals(false, viewModel.near.value.isFromMiddle)
        }

    @Test
    fun onceTheyMoveTheMapItsMiddleCountsWhenItRests() =
        test { viewModel ->
            viewModel.onCommuter(farAway, isFollowing = true)
            assertEquals(emptyList(), routesOf(viewModel))
            viewModel.onMapMoveByHand()
            assertEquals(emptyList(), routesOf(viewModel))
            viewModel.onMapRest(stop)
            assertEquals(listOf("route"), routesOf(viewModel))
            assertEquals(true, viewModel.near.value.isFromMiddle)
        }

    @Test
    fun noneNearTheCommuterIsToldOnceAnOpen() =
        test { viewModel ->
            viewModel.onCommuter(farAway, isFollowing = true)
            routesOf(viewModel)
            advanceTimeBy(5.seconds)
            viewModel.onCommuter(LngLat(121.3, 14.9), isFollowing = true)
            routesOf(viewModel)
            advanceTimeBy(5.seconds)
            assertEquals(1, events.count { it == UsageEvent.NoneNear })
        }

    @Test
    fun aListRoundTheMiddleOrFilteredIsNotTold() =
        test { viewModel ->
            viewModel.onMapMoveByHand()
            viewModel.onMapRest(farAway)
            routesOf(viewModel)
            advanceTimeBy(5.seconds)
            viewModel.show(map, fares, setOf(ModePick.Ferry))
            viewModel.onCommuter(stop, isFollowing = true)
            assertEquals(emptyList(), routesOf(viewModel))
            advanceTimeBy(5.seconds)
            assertEquals(0, events.count { it == UsageEvent.NoneNear })
        }

    @Test
    fun theFilterNarrowsThem() =
        test { viewModel ->
            viewModel.onCommuter(stop, isFollowing = true)
            assertEquals(listOf("route"), routesOf(viewModel))
            viewModel.show(map, fares, setOf(ModePick.Ferry))
            assertEquals(emptyList(), routesOf(viewModel))
        }

    @Test
    fun theListStaysWhileTheMapIsMovedAgain() =
        test { viewModel ->
            viewModel.onMapMoveByHand()
            viewModel.onMapRest(stop)
            assertEquals(listOf("route"), routesOf(viewModel))
            viewModel.onMapMoveByHand()
            assertEquals(listOf("route"), routesOf(viewModel))
            viewModel.onMapRest(farAway)
            assertEquals(emptyList(), routesOf(viewModel))
        }

    @Test
    fun askingWhereTheyAreKeepsTheListUntilThePhoneKnows() =
        test { viewModel ->
            viewModel.onMapMoveByHand()
            viewModel.onMapRest(stop)
            viewModel.onCommuter(at = null, isFollowing = true)
            assertEquals(listOf("route"), routesOf(viewModel))
            viewModel.onCommuter(farAway, isFollowing = true)
            assertEquals(emptyList(), routesOf(viewModel))
        }

    @Test
    fun aSmallMoveWorksNothingOutAgain() =
        test { viewModel ->
            viewModel.onCommuter(stop, isFollowing = true)
            routesOf(viewModel)
            val turn = viewModel.near.value.turn
            viewModel.onCommuter(stop.copy(lat = stop.lat + 0.0001), isFollowing = true)
            routesOf(viewModel)
            assertEquals(turn, viewModel.near.value.turn)
            viewModel.onCommuter(stop.copy(lat = stop.lat + 0.001), isFollowing = true)
            routesOf(viewModel)
            assertEquals(turn + 1, viewModel.near.value.turn)
        }

    @Test
    fun noTextOfTheListSaysHowFarOffARouteIs() =
        test { viewModel ->
            viewModel.onCommuter(stop, isFollowing = true)
            routesOf(viewModel)
            assertEquals(false, "10 m" in viewModel.near.value.toString())
        }
}
