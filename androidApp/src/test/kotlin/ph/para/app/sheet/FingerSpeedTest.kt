package ph.para.app.sheet

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FingerSpeedTest {
    private val speed = FingerSpeed()

    @Test
    fun itIsTheSpeedOfTheLast50Ms() {
        speed.start(0, 600f)
        // Slowly, and then fast.
        for (ms in 10L..100L step 10) speed.move(ms, 600f - ms / 10)
        for (ms in 110L..150L step 10) speed.move(ms, 590f - (ms - 100) * 2)
        speed.lift(155)
        assertEquals(2f, speed.upwards(), absoluteTolerance = 0.01f)
    }

    /** The website's own case: 0 to 3 px/ms over 120 ms, a move each 8 ms. */
    @Test
    fun aFlickStillSpeedingUpIsReadNearItsSpeedAsItLifts() {
        var y = 600f
        speed.start(0, y)
        for (ms in 8L..120L step 8) {
            y -= 3f * ms / 120 * 8
            speed.move(ms, y)
        }
        speed.lift(124)
        assertTrue(speed.upwards() > 2.3f, "${speed.upwards()}")
    }

    @Test
    fun heldStillBeforeItLiftsItHasNone() {
        speed.start(0, 600f)
        speed.move(16, 560f)
        speed.lift(97)
        assertEquals(0f, speed.upwards())
    }
}
