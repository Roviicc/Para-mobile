package ph.para.app.sheet

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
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

    /** It trembles as it lifts: a little down in all, and up at the last. */
    @Test
    fun aSheetPutDownByItsBarStaysWhereItIsPut() {
        show()
        // Each leaves another remainder of its sums, which is nothing for the list to go on by.
        repeat(20) { turn ->
            val from = state.shownDp
            val odd = turn * 0.003f
            rule.onNodeWithTag("bar").performTouchInput {
                down(Offset(centerX, 10f))
                // The last five take 50 ms, over which its speed is read.
                val steps = listOf(24f, 9f, -13f, -1.5f, 0.37f + odd, 0.29f, 0.31f + odd, 0.11f)
                steps.forEach { moveBy(Offset(0f, -it), delayMillis = STEP_MS) }
                up()
            }
            rule.waitForIdle()
            assertTrue(state.rest is SheetRest.Share, "turn $turn: ${state.rest} from $from")
            assertEquals(from, state.shownDp, absoluteTolerance = 40f)
        }
    }

    /** At the top it all fits, and only under a lower sheet does it end with room to scroll. */
    @Test
    fun aListThatFitsAtTheTopIsNotTakenPastItsEnd() {
        show(rows = 5)
        flick(upPx = 60f, speed = 1f)
        assertTrue(state.isFull)
        assertEquals(0, scrolled)
    }

    @Test
    fun aListThatFitsAtTheTopIsNotDraggedPastItsEnd() {
        show(rows = 5)
        rule.onNodeWithTag("bar").performTouchInput { down(Offset(centerX, 10f)) }
        // A move each frame, as a finger's are.
        repeat(40) {
            rule.onRoot().performTouchInput { moveBy(Offset(0f, -8f), delayMillis = 16) }
            rule.waitForIdle()
        }
        assertTrue(state.isFull)
        assertEquals(0, scrolled)
    }

    /** Swiped home from the bottom of the screen, it is not thrown on the way. */
    private fun aGestureThePhoneTakesThrowsNothing(tag: String) {
        show()
        val from = state.shownDp
        rule.onNodeWithTag(tag).performTouchInput {
            down(Offset(centerX, 10f))
            swipe(upPx = 60f, speed = 2f)
            cancel()
        }
        rule.waitForIdle()
        assertTrue(state.rest is SheetRest.Share)
        assertTrue(state.shownDp - from in 30f..70f, "${state.shownDp - from}")
        assertEquals(0, scrolled)
    }

    @Test
    fun aSwipeOnTheRowsThatThePhoneTakesThrowsNothing() = aGestureThePhoneTakesThrowsNothing("rows")

    @Test
    fun aSwipeOnTheBarThatThePhoneTakesThrowsNothing() = aGestureThePhoneTakesThrowsNothing("bar")

    /** Until it is measured, a column says that it can be scrolled for ever. */
    @Test
    fun aColumnHasRoomOnlyOnceItIsMeasured() {
        val column = ScrollState(0)
        assertEquals(0f, column.roomBelowPx())
        rule.setContent {
            Column(Modifier.height(100.dp).verticalScroll(column)) { Box(Modifier.height(250.dp)) }
        }
        rule.waitForIdle()
        assertEquals(150f, column.roomBelowPx())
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
