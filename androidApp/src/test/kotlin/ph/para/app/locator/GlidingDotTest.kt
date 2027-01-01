package ph.para.app.locator

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import ph.para.app.Frames
import ph.para.shared.model.LngLat
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class)
class GlidingDotTest {
    private val here = LngLat(lng = 121.0, lat = 14.6)

    /** About 11 m on, as a walk's next fix is. */
    private val aStepOn = LngLat(lng = 121.0001, lat = 14.6)

    /** About 215 m on. */
    private val farOff = LngLat(lng = 121.002, lat = 14.6)

    private fun test(block: suspend CoroutineScope.(TestScope) -> Unit) =
        TestScope().let { scope -> scope.runTest { launch(Frames(scope)) { block(scope) } } }

    @Test
    fun itGlidesToTheNextFixInTheCamerasTime() =
        test { scope ->
            val dot = GlidingDot(here)
            val gliding = launch { dot.goTo(aStepOn, isStill = false) }
            delay(100.milliseconds)
            assertTrue(assertNotNull(dot.at).lng in 121.00001..121.00009)
            gliding.join()
            assertEquals(aStepOn, dot.at)
            assertTrue(scope.currentTime in 400L..440L)
        }

    @Test
    fun anotherFixMeanwhileTakesItOnFromWhereItIs() =
        test {
            val dot = GlidingDot(here)
            val first = launch { dot.goTo(aStepOn, isStill = false) }
            delay(100.milliseconds)
            first.cancelAndJoin()
            val there = assertNotNull(dot.at)
            val second = launch { dot.goTo(here, isStill = false) }
            delay(20.milliseconds)
            assertTrue(assertNotNull(dot.at).lng in here.lng..there.lng)
            second.join()
            assertEquals(here, dot.at)
        }

    @Test
    fun itJumpsWhereNobodyWentTheWay() =
        test { scope ->
            val dot = GlidingDot(here)
            dot.goTo(farOff, isStill = false)
            assertEquals(farOff, dot.at)
            assertEquals(0, scope.currentTime)
        }

    @Test
    fun theFirstFixIsSimplyThereAndSoIsOneAfterNone() =
        test { scope ->
            val dot = GlidingDot(first = null)
            dot.goTo(here, isStill = false)
            assertEquals(here, dot.at)
            dot.goTo(null, isStill = false)
            assertEquals(null, dot.at)
            dot.goTo(aStepOn, isStill = false)
            assertEquals(aStepOn, dot.at)
            assertEquals(0, scope.currentTime)
        }

    @Test
    fun withNoAnimationsItIsAtEachFixAtOnce() =
        test { scope ->
            val dot = GlidingDot(here)
            dot.goTo(aStepOn, isStill = true)
            assertEquals(aStepOn, dot.at)
            assertEquals(0, scope.currentTime)
        }
}
