package ph.para.app.sheet

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import ph.para.app.EmptyActivity
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val ROW = 60
private const val STEP_MS = 10L

/** A sheet and its list, moved by a finger as one long surface. A pixel is a dp here. */
@RunWith(RobolectricTestRunner::class)
class OneScrollTest {
    @get:Rule(order = 0)
    val activity = EmptyActivity()

    @get:Rule(order = 1)
    val rule = createComposeRule()

    private val state = SheetState(SheetRest.Share(0.5f))
    private val list = LazyListState()

    private fun show(rows: Int = 60) {
        rule.setContent {
            CardSheet("Routes", isDocked = false, state, list = list) { room ->
                Box(Modifier.fillMaxWidth().height(40.dp).testTag("bar"))
                LazyColumn(Modifier.testTag("rows"), list, room.listEnd) {
                    items(rows) { Box(Modifier.fillMaxWidth().height(ROW.dp)) }
                }
            }
        }
        rule.waitForIdle()
    }

    private val scrolled: Int
        get() = list.firstVisibleItemIndex * ROW + list.firstVisibleItemScrollOffset

    /** Moves so far in even steps, at so many pixels a millisecond. */
    private fun TouchInjectionScope.swipe(
        upPx: Float,
        speed: Float,
    ) {
        val steps = (kotlin.math.abs(upPx) / (speed * STEP_MS)).toInt()
        repeat(steps) { moveBy(Offset(0f, -upPx / steps), delayMillis = STEP_MS) }
    }

    private fun flick(
        upPx: Float,
        speed: Float,
        on: String = "rows",
    ) {
        rule.onNodeWithTag(on).performTouchInput {
            down(Offset(centerX, 10f))
            swipe(upPx, speed)
            up()
        }
        rule.waitForIdle()
    }

    @Test
    fun aFlickUpTakesTheSheetToTheTopAndTheListOn() {
        show()
        flick(upPx = 60f, speed = 1f)
        assertEquals(SheetRest.Full, state.rest)
        // As far as the finger goes in 250 ms.
        assertEquals(250f, scrolled.toFloat(), absoluteTolerance = 15f)
    }

    @Test
    fun aFlickOnTheSheetsOwnBarDoesSoToo() {
        show()
        flick(upPx = 60f, speed = 1f, on = "bar")
        assertEquals(SheetRest.Full, state.rest)
        assertEquals(250f, scrolled.toFloat(), absoluteTolerance = 15f)
    }

    @Test
    fun overAListTooShortToScrollItOnlyGoesToTheTop() {
        show(rows = 2)
        flick(upPx = 60f, speed = 1f)
        assertEquals(SheetRest.Full, state.rest)
        assertEquals(0, scrolled)
    }

    @Test
    fun aSlowDragLeftBelowTheTopRestsThere() {
        show()
        val from = state.shownDp
        flick(upPx = 60f, speed = 0.2f)
        assertTrue(state.rest is SheetRest.Share)
        // And as far on as so slow a throw goes.
        assertTrue(state.shownDp - from in 40f..120f, "${state.shownDp - from}")
        assertEquals(0, scrolled)
    }

    /** It eases to a stop, and trembles a little as it lifts. */
    @Test
    fun aSheetPutDownByItsBarStaysWhereItIsPut() {
        show()
        val from = state.shownDp
        rule.onNodeWithTag("bar").performTouchInput {
            down(Offset(centerX, 10f))
            for (step in listOf(23f, 17f, 13f, 9f, 7f, 5f, 3f, 2f, 1f, 1f, -0.5f, -0.5f)) {
                moveBy(Offset(0f, -step), delayMillis = STEP_MS)
            }
            up()
        }
        rule.waitForIdle()
        assertTrue(state.rest is SheetRest.Share)
        assertTrue(state.shownDp - from in 50f..90f, "${state.shownDp - from}")
    }

    /** At the top it all fits, and only under a lower sheet does it end with room to scroll. */
    @Test
    fun aListThatFitsAtTheTopIsNotTakenPastItsEnd() {
        show(rows = 5)
        flick(upPx = 60f, speed = 1f)
        assertEquals(0, scrolled)
        rule.onNodeWithTag("bar").performTouchInput {
            down(Offset(centerX, 10f))
            swipe(upPx = 300f, speed = 0.4f)
        }
        rule.waitForIdle()
        assertEquals(0, scrolled)
    }

    @Test
    fun aListWithLittleLeftIsTakenToItsEnd() {
        show(rows = 9)
        val full =
            with(rule.density) {
                rule
                    .onNodeWithTag("rows")
                    .fetchSemanticsNode()
                    .size.height
            }
        println(
            "ROOM ${list.roomBelowPx()} ${state.hiddenDp} ${list.layoutInfo.visibleItemsInfo.map{
                it.offset
            }} ${list.layoutInfo.viewportEndOffset} ${list.layoutInfo.afterContentPadding}",
        )
        flick(upPx = 60f, speed = 2f)
        assertTrue(state.isFull)
        assertEquals(9 * ROW - full, scrolled, "of $full")
    }

    private fun aSlowDragPastTheTopAndBackOn(tag: String) {
        show()
        val from = state.shownDp
        rule.onNodeWithTag(tag).performTouchInput {
            down(Offset(centerX, 10f))
            swipe(upPx = 400f, speed = 0.4f)
        }
        rule.waitForIdle()
        assertTrue(state.isFull)
        assertTrue(scrolled > 0)
        rule.onNodeWithTag(tag).performTouchInput { swipe(upPx = -400f, speed = 0.4f) }
        rule.waitForIdle()
        assertEquals(0, scrolled)
        // Back where it was, but for what the finger went before it was a drag.
        assertEquals(from, state.shownDp, absoluteTolerance = 20f)
        rule.onNodeWithTag(tag).performTouchInput { up() }
        rule.waitForIdle()
    }

    @Test
    fun aSlowDragTakesTheSheetThenTheListAndBack() = aSlowDragPastTheTopAndBackOn("rows")

    @Test
    fun aSlowDragOnTheBarDoesSoToo() = aSlowDragPastTheTopAndBackOn("bar")

    @Test
    fun aListThrownBackToItsTopBringsTheSheetDown() {
        show()
        flick(upPx = 60f, speed = 0.6f)
        assertTrue(scrolled > 0)
        flick(upPx = -100f, speed = 2f)
        assertEquals(0, scrolled)
        assertFalse(state.isFull)
        assertTrue(state.shownDp >= LOW_DP)
    }

    @Test
    fun aListThatStopsShortOfItsTopLeavesTheSheetThere() {
        show()
        flick(upPx = 100f, speed = 3f)
        flick(upPx = 100f, speed = 3f)
        val far = scrolled
        flick(upPx = -60f, speed = 0.3f)
        assertTrue(scrolled in 1..<far)
        assertTrue(state.isFull)
    }

    @Test
    fun aSecondFlickAsTheSheetRisesCarriesOn() {
        show()
        rule.mainClock.autoAdvance = false
        val rows = rule.onNodeWithTag("rows")
        rows.performTouchInput {
            down(Offset(centerX, 10f))
            swipe(upPx = 40f, speed = 1f)
            up()
        }
        rule.mainClock.advanceTimeBy(64)
        assertFalse(state.isFull)
        rows.performTouchInput {
            down(Offset(centerX, 10f))
            swipe(upPx = 40f, speed = 2f)
            up()
        }
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        assertEquals(SheetRest.Full, state.rest)
        assertEquals(500f, scrolled.toFloat(), absoluteTolerance = 30f)
    }

    @Test
    fun nothingStopsBetweenTheSheetAndItsList() {
        show()
        rule.mainClock.autoAdvance = false
        rule.onNodeWithTag("rows").performTouchInput {
            down(Offset(centerX, 10f))
            swipe(upPx = 60f, speed = 1.5f)
            up()
        }
        rule.mainClock.advanceTimeBy(32)

        fun gone() = state.shownDp + scrolled
        var last = gone()
        // At 1.5 dp a millisecond, 24 dp a frame, until the list is well on its way.
        while (scrolled < 60) {
            rule.mainClock.advanceTimeByFrame()
            assertTrue(gone() - last in 20f..26f, "${gone() - last} at $last")
            last = gone()
        }
    }

    @Test
    fun aFingerStopsTheListWhereItIs() {
        show()
        rule.mainClock.autoAdvance = false
        rule.onNodeWithTag("rows").performTouchInput {
            down(Offset(centerX, 10f))
            swipe(upPx = 60f, speed = 2f)
            up()
        }
        while (scrolled < 100) rule.mainClock.advanceTimeByFrame()
        // On the bar, which the list itself knows nothing of.
        rule.onNodeWithTag("bar").performTouchInput { down(center) }
        rule.mainClock.advanceTimeByFrame()
        val stopped = scrolled
        rule.onNodeWithTag("bar").performTouchInput { up() }
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        assertEquals(stopped, scrolled)
        assertTrue(state.isFull)
    }

    /** The list goes by itself here, and not by what the sheet handed it. */
    @Test
    fun aFingerOnTheBarStopsAListThrownBackAndTheSheetStaysUnderIt() {
        show()
        repeat(3) { flick(upPx = 100f, speed = 3f) }
        val far = scrolled
        rule.mainClock.autoAdvance = false
        rule.onNodeWithTag("rows").performTouchInput {
            down(Offset(centerX, 10f))
            swipe(upPx = -100f, speed = 3f)
            up()
        }
        rule.mainClock.advanceTimeBy(48)
        rule.onNodeWithTag("bar").performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(32)
        val stopped = scrolled
        assertTrue(stopped in 1..<far)
        rule.mainClock.advanceTimeBy(2_000)
        assertEquals(stopped, scrolled)
        assertTrue(state.isFull)
        rule.onNodeWithTag("bar").performTouchInput { up() }
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        assertEquals(stopped, scrolled)
    }

    @Test
    fun aWheelTakesTheListToItsTopAndNeverTheSheet() {
        show()
        flick(upPx = 60f, speed = 1f)
        rule.onNodeWithTag("rows").performMouseInput {
            moveTo(Offset(centerX, 10f))
            repeat(40) { scroll(-10f) }
        }
        rule.waitForIdle()
        assertEquals(0, scrolled)
        assertTrue(state.isFull)
    }
}
