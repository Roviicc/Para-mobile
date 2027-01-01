package ph.para.app.locator

import androidx.compose.ui.MotionDurationScale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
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

    /** About 190 m on, and then 215. */
    private val aLongStepOn = LngLat(lng = 121.00177, lat = 14.6)
    private val farOff = LngLat(lng = 121.002, lat = 14.6)

    private fun test(block: suspend CoroutineScope.(TestScope) -> Unit) =
        TestScope().let { scope -> scope.runTest { launch(Frames(scope)) { block(scope) } } }

    @Test
    fun itGlidesToTheNextFixInTheCamerasTime() =
        test { scope ->
            val dot = GlidingDot(here)
            val gliding = launch { dot.goTo(aStepOn, isStill = false) }
            delay(100.milliseconds)
            // A quarter of its time in, the camera's curve is past half of the way.
            assertTrue(assertNotNull(dot.at).lng in 121.00004..121.00007)
            gliding.join()
            assertEquals(aStepOn, dot.at)
            assertTrue(scope.currentTime in 400L..440L)
        }

    @Test
    fun anotherFixMeanwhileTakesItOnFromWhereItIs() =
        test { scope ->
            val dot = GlidingDot(here)
            val first = launch { dot.goTo(aStepOn, isStill = false) }
            delay(100.milliseconds)
            first.cancelAndJoin()
            val there = assertNotNull(dot.at)
            val second = launch { dot.goTo(here, isStill = false) }
            val from = scope.currentTime
            delay(40.milliseconds)
            val onItsWay = assertNotNull(dot.at).lng
            assertTrue(onItsWay > here.lng && onItsWay < there.lng)
            second.join()
            assertTrue(scope.currentTime - from in 400L..440L)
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
    fun itStillGlidesAStepShortOfThat() =
        test { scope ->
            val dot = GlidingDot(here)
            dot.goTo(aLongStepOn, isStill = false)
            assertEquals(aLongStepOn, dot.at)
            assertTrue(scope.currentTime >= 400)
        }

    /** The phone's animations at half their time, as its developer options can have them. */
    @Test
    fun itKeepsToTheCamerasTimeWhateverThePhonesSpeed() =
        test { scope ->
            val quick =
                object : MotionDurationScale {
                    override val scaleFactor = 0.5f
                }
            withContext(quick) { GlidingDot(here).goTo(aStepOn, isStill = false) }
            assertTrue(scope.currentTime >= 400)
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
