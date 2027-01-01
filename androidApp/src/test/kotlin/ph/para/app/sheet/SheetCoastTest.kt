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
        listRoomDp: Float = 0f,
    ) = landingAfter(shownDp, Release(velocity, listRoomDp), MAP, heights)

    /** How fast a coast goes as it sets out and as it gets there, in dp a millisecond. */
    private fun speedsOf(
        coast: Coast,
        travelDp: Float,
    ): Pair<Float, Float> {
        val (early, late) = coast.easing.transform(0.01f) to 1 - coast.easing.transform(0.99f)
        return travelDp * early / (0.01f * coast.ms) to travelDp * late / (0.01f * coast.ms)
    }

    @Test
    fun aSheetPutDownStaysInItsUsualGlide() {
        val landing = letGo(400f, velocity = 0.05f)
        assertEquals(SheetRest.Share(0.5f), landing.rest)
        assertNull(landing.coast)
        assertNull(landing.list)
    }

    @Test
    fun slowerThanAFlickItGoesAsFarAsItIsFast() {
        val slow = letGo(300f, velocity = 0.2f, listRoomDp = 5000f)
        val fast = letGo(300f, velocity = 0.49f, listRoomDp = 5000f)
        assertEquals(350f, slow.rest.shownDp(MAP, heights), absoluteTolerance = 0.01f)
        assertEquals(422.5f, fast.rest.shownDp(MAP, heights), absoluteTolerance = 0.01f)
        assertEquals(FREE_COAST_MS, slow.coast?.ms)
        assertEquals(FREE_COAST_MS, fast.coast?.ms)
        assertNull(fast.list)
    }

    @Test
    fun withNoListAFlickUpStopsSoftlyAtTheTop() {
        val landing = letGo(700f, velocity = 2f)
        assertEquals(SheetRest.Full, landing.rest)
        assertEquals(150, landing.coast?.ms)
        assertNull(landing.list)
    }

    @Test
    fun aFlickUpGoesToTheTopAtTheFingersSpeedAndTheListGoesOnAtIt() {
        for ((shownDp, velocity) in listOf(230f to 1.5f, 700f to 2f)) {
            val landing = letGo(shownDp, velocity, listRoomDp = 5000f)
            assertEquals(SheetRest.Full, landing.rest)
            val coast = assertNotNull(landing.coast)
            assertEquals((MAP - shownDp) / velocity, coast.ms.toFloat(), absoluteTolerance = 1f)
            val (leaves, arrives) = speedsOf(coast, MAP - shownDp)
            assertEquals(velocity, leaves, absoluteTolerance = 0.05f)
            assertEquals(velocity, arrives, absoluteTolerance = 0.05f)
            val list = assertNotNull(landing.list)
            assertEquals(coast.ms, list.afterMs)
            assertEquals(velocity * COAST_REACH_MS, list.dp)
        }
    }

    @Test
    fun theSlowestFlickTakesNoLongerThanAFreeCoast() {
        val landing = letGo(LOW_DP, CARRY_SPEED, listRoomDp = 5000f)
        assertEquals(SheetRest.Full, landing.rest)
        val coast = assertNotNull(landing.coast)
        assertEquals(FREE_COAST_MS, coast.ms)
        val (leaves, arrives) = speedsOf(coast, MAP - LOW_DP)
        assertEquals(CARRY_SPEED, leaves, absoluteTolerance = 0.05f)
        assertEquals(CARRY_SPEED, arrives, absoluteTolerance = 0.05f)
    }

    @Test
    fun theLessListThereIsTheSlowerItIsGoneInto() {
        // A fifth of the 500 dp that the throw would take it.
        val landing = letGo(700f, velocity = 2f, listRoomDp = 100f)
        assertEquals(100f, landing.list?.dp)
        val coast = assertNotNull(landing.coast)
        assertEquals(130, coast.ms)
        assertEquals(0.4f, speedsOf(coast, 100f).second, absoluteTolerance = 0.05f)
    }

    @Test
    fun atTheTopAlreadyOnlyTheListGoesOn() {
        val landing = letGo(MAP, velocity = 1f, listRoomDp = 5000f)
        assertEquals(SheetRest.Full, landing.rest)
        assertNull(landing.coast)
        assertEquals(0, landing.list?.afterMs)
        assertEquals(250f, landing.list?.dp)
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
    fun aCoastLeavesAtTheFingersSpeed() {
        val coast = assertNotNull(letGo(700f, velocity = -0.8f).coast)
        val firstFrame = 200f * coast.easing.transform(16f / coast.ms)
        assertTrue(firstFrame in 12f..13f, "$firstFrame")
    }
}
