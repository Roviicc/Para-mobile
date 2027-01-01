package ph.para.app.sheet

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val MAP = 800f

/** The website's own numbers, from sheet-coast.ts, at a dp to a pixel. */
class SheetCoastTest {
    private val heights = sheetHeights(MAP, contentDp = null)

    private fun letGo(
        shownDp: Float,
        velocity: Float,
        isStill: Boolean = false,
        hasList: Boolean = false,
    ) = landingAfter(shownDp, Release(velocity, isStill, hasList), MAP, heights)

    @Test
    fun aSheetPutDownStaysInItsUsualGlide() {
        val landing = letGo(400f, velocity = 0.05f)
        assertEquals(SheetRest.Share(0.5f), landing.rest)
        assertNull(landing.coast)
    }

    @Test
    fun aThrowGoesAsFarAsItIsFast() {
        val slow = letGo(300f, velocity = 0.4f)
        val fast = letGo(300f, velocity = 0.8f)
        assertEquals(400f, slow.rest.shownDp(MAP, heights), absoluteTolerance = 0.01f)
        assertEquals(500f, fast.rest.shownDp(MAP, heights), absoluteTolerance = 0.01f)
        assertEquals(FREE_COAST_MS, slow.coast?.ms)
        assertEquals(FREE_COAST_MS, fast.coast?.ms)
    }

    @Test
    fun aThrowStopsSoftlyAtTheTopAndSooner() {
        val landing = letGo(700f, velocity = 2f)
        assertEquals(SheetRest.Full, landing.rest)
        assertEquals(150, landing.coast?.ms)
        assertEquals(0f, landing.speedLeft)
    }

    @Test
    fun aListGoesOnWithWhatIsLeftOfAThrowPastTheTop() {
        val landing = letGo(700f, velocity = 2f, hasList = true)
        assertEquals(SheetRest.Full, landing.rest)
        // A fifth of the way on a curve of three: 1 - 0.8^(1/3) of the time.
        assertEquals(54, landing.coast?.ms)
        assertEquals(1.72f, landing.speedLeft, absoluteTolerance = 0.01f)
    }

    @Test
    fun aThrowThatEndsNearLowIsDrawnInToIt() {
        val landing = letGo(400f, velocity = -1f)
        assertEquals(SheetRest.Low, landing.rest)
        assertEquals(FREE_COAST_MS, landing.coast?.ms)
    }

    @Test
    fun againstTheFingerThereIsNoSpeedToStartWith() {
        val landing = letGo(110f, velocity = 0.11f)
        assertEquals(SheetRest.Low, landing.rest)
        assertNull(landing.coast)
    }

    @Test
    fun withNoAnimationsAThrowCarriesNothingOn() {
        val landing = letGo(400f, velocity = 2f, isStill = true, hasList = true)
        assertEquals(SheetRest.Share(0.5f), landing.rest)
        assertNull(landing.coast)
        assertEquals(0f, landing.speedLeft)
    }

    @Test
    fun aCoastLeavesAtTheFingersSpeed() {
        val coast = assertNotNull(letGo(300f, velocity = 0.8f).coast)
        val firstFrame = 200f * coast.easing.transform(16f / coast.ms)
        assertTrue(firstFrame in 12f..13f, "$firstFrame")
    }
}
