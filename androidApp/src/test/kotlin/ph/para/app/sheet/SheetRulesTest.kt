package ph.para.app.sheet

import kotlin.test.Test
import kotlin.test.assertEquals

private const val MAP = 800f

class SheetRulesTest {
    private val tall = sheetHeights(MAP, contentDp = null)
    private val short = sheetHeights(MAP, contentDp = 300f)

    private fun letGo(
        shownDp: Float,
        velocity: Float = 0f,
        hasTwoRests: Boolean = false,
    ) = restAfter(shownDp, velocity, MAP, if (hasTwoRests) short else tall, hasTwoRests)

    @Test
    fun aSheetIsNoTallerThanWhatItHolds() {
        assertEquals(SheetHeights(low = 80f, full = 800f), tall)
        assertEquals(SheetHeights(low = 80f, full = 300f), short)
        assertEquals(SheetHeights(low = 50f, full = 50f), sheetHeights(MAP, contentDp = 50f))
    }

    @Test
    fun aSheetLetGoStaysWhereItIsLeft() = assertEquals(SheetRest.Share(0.5f), letGo(400f))

    @Test
    fun nearAnEndItGoesToTheEnd() {
        assertEquals(SheetRest.Low, letGo(150f))
        assertEquals(SheetRest.Full, letGo(799.5f))
    }

    @Test
    fun aThrownSheetGoesAllTheWay() {
        assertEquals(SheetRest.Full, letGo(200f, velocity = 2f))
        assertEquals(SheetRest.Low, letGo(700f, velocity = -2f))
    }

    @Test
    fun aSheetWithTwoRestsNeverStaysBetween() {
        assertEquals(SheetRest.Low, letGo(180f, hasTwoRests = true))
        assertEquals(SheetRest.Full, letGo(200f, hasTwoRests = true))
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
