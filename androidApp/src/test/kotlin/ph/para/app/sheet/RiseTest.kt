package ph.para.app.sheet

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import ph.para.app.Frames
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

private const val HEIGHT = 200f

@OptIn(ExperimentalCoroutinesApi::class)
class RiseTest {
    private fun test(block: suspend CoroutineScope.(Rise) -> Unit) =
        TestScope().let { scope ->
            val rise = Rise(isOpen = true).apply { measure(HEIGHT) }
            scope.runTest { launch(Frames(scope)) { block(rise) } }
        }

    @Test
    fun itFollowsAFingerDownAndNoFartherUpThanItStood() =
        test { rise ->
            assertEquals(0f, rise.pullBy(-20f))
            assertEquals(50f, rise.pullBy(50f))
            assertEquals(0.75f, rise.share())
            assertEquals(-50f, rise.pullBy(-80f))
            assertFalse(rise.isPulled)
        }

    @Test
    fun pulledLessThanHalfWayItGoesBackUp() =
        test { rise ->
            rise.pullBy(80f)
            assertFalse(rise.letGo(velocity = 0f, HEIGHT))
            assertEquals(1f, rise.share())
        }

    @Test
    fun pulledPastHalfWayOrThrownDownItCloses() =
        test { rise ->
            rise.pullBy(20f)
            assertTrue(rise.letGo(velocity = -0.5f, HEIGHT))
            rise.pullBy(100f)
            assertTrue(rise.letGo(velocity = 0f, HEIGHT))
            // Thrown back up, it stays.
            assertFalse(rise.letGo(velocity = 2f, HEIGHT))
        }

    @Test
    fun itSinksFromWhereTheFingerLeftItAndThenIsGone() =
        test { rise ->
            rise.pullBy(120f)
            rise.letGo(velocity = -1f, HEIGHT)
            val sinking = launch { rise.goTo(isOpen = false) }
            delay(80.milliseconds)
            assertTrue(rise.isLeaving)
            // Fast at first, as the finger was, where a sheet closed by a button is slow at first.
            assertTrue(rise.share() in 0.01f..0.3f)
            // No finger takes it back now.
            assertEquals(0f, rise.pullBy(-50f))
            sinking.join()
            assertEquals(0f, rise.share())
            assertFalse(rise.isInSight)
        }

    @Test
    fun aFingerStopsItAsItRises() =
        test { rise ->
            rise.goTo(isOpen = false)
            val rising = launch { rise.goTo(isOpen = true) }
            delay(64.milliseconds)
            val there = rise.share()
            rise.pullBy(0f)
            rising.join()
            assertTrue(there in 0.1f..0.99f)
            assertEquals(there, rise.share())
            // Hardly pulled at all, it goes on up.
            assertFalse(rise.letGo(velocity = 0f, HEIGHT))
            assertEquals(1f, rise.share())
        }

    /** On a wide screen it starts in the middle, and has farther to go than its height. */
    @Test
    fun halfItsOwnHeightIsEnoughWhereItHasFartherToGo() =
        test { rise ->
            rise.measure(4 * HEIGHT)
            assertEquals(120f, rise.pullBy(120f), absoluteTolerance = 0.01f)
            assertTrue(rise.letGo(velocity = 0f, HEIGHT))
        }
}
