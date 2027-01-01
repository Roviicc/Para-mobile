package ph.para.app.filter

import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import ph.para.app.direction
import ph.para.shared.domain.ModePick
import ph.para.shared.model.Line
import ph.para.shared.model.LngLat
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class FilterTest {
    private val line = Line(listOf(LngLat(121.0, 14.6), LngLat(121.1, 14.5)))

    @BeforeTest
    fun useAMainThread() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun putMainBack() = Dispatchers.resetMain()

    @Test
    fun aRoutesTwoDirectionsAreOneRouteAndOneNotDrawnIsNone() {
        val jeeps = listOf(direction("there", line), direction("back", line))
        assertEquals(1, routesLeft(jeeps, emptySet()))
        assertEquals(1, routesLeft(jeeps, setOf(ModePick.Jeep)))
        assertEquals(0, routesLeft(jeeps, setOf(ModePick.Ferry)))
        assertEquals(0, routesLeft(listOf(direction("slot", null)), emptySet()))
    }

    @Test
    fun aPickTurnedTwiceIsAsItWas() {
        val bus = emptySet<ModePick>().toggled(ModePick.Bus)
        assertEquals(setOf(ModePick.Bus), bus)
        assertEquals(emptySet(), bus.toggled(ModePick.Bus))
    }

    @Test
    fun thePicksAreThereAgainAfterAndroidClosedTheApp() {
        val savedState = SavedStateHandle()
        FilterViewModel(savedState).pick(setOf(ModePick.Train, ModePick.Jeep))
        assertEquals(
            setOf(ModePick.Jeep, ModePick.Train),
            FilterViewModel(savedState).picks.value,
        )
    }
}
