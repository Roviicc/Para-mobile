package ph.para.app.sheet

import kotlin.test.Test
import kotlin.test.assertEquals

private const val MAP = 800f

class SheetRulesTest {
    private val tall = sheetHeights(MAP, contentDp = null)
    private val short = sheetHeights(MAP, contentDp = 300f)

    @Test
    fun aSheetIsNoTallerThanWhatItHolds() {
        assertEquals(SheetHeights(low = 80f, full = 800f), tall)
        assertEquals(SheetHeights(low = 80f, full = 300f), short)
        assertEquals(SheetHeights(low = 50f, full = 50f), sheetHeights(MAP, contentDp = 50f))
    }

    @Test
    fun aSheetRestsWhereItStopsButNearAnEndAtTheEnd() {
        assertEquals(SheetRest.Share(0.5f), restAt(400f, MAP, tall))
        assertEquals(SheetRest.Low, restAt(150f, MAP, tall))
        assertEquals(SheetRest.Full, restAt(799.5f, MAP, tall))
    }

    @Test
    fun aSheetWithTwoRestsNeverStaysBetween() {
        assertEquals(SheetRest.Low, twoRestsAfter(180f, velocity = 0f, short))
        assertEquals(SheetRest.Full, twoRestsAfter(200f, velocity = 0f, short))
        assertEquals(SheetRest.Full, twoRestsAfter(100f, velocity = 2f, short))
        assertEquals(SheetRest.Low, twoRestsAfter(290f, velocity = -2f, short))
    }

    @Test
    fun theHandleRaisesAThirdAtATimeThenLowers() {
        fun step(rest: SheetRest) = stepFrom(rest, MAP, tall, hasTwoRests = false)
        val once = step(SheetRest.Low)
        assertEquals(346.67f, once.shownDp(MAP, tall), absoluteTolerance = 0.1f)
        assertEquals(SheetRest.Full, step(step(once)))
        assertEquals(SheetRest.Low, step(SheetRest.Full))
    }

    @Test
    fun aShareIsNeverUnderLowOrOverFull() {
        assertEquals(80f, SheetRest.Share(0.01f).shownDp(MAP, tall))
        assertEquals(300f, SheetRest.Share(0.9f).shownDp(MAP, short))
    }
}
