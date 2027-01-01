package ph.para.app.sheet

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTestConfig
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import ph.para.app.EmptyActivity
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private object NoAnimations : MotionDurationScale {
    override val scaleFactor = 0f
}

/** With the phone's animations removed, a throw ends where it would have, and at once. */
@RunWith(RobolectricTestRunner::class)
class StillOneScrollTest {
    @get:Rule(order = 0)
    val activity = EmptyActivity()

    @get:Rule(order = 1)
    val rule = createComposeRule(ComposeUiTestConfig(effectContext = NoAnimations))

    private val state = SheetState(SheetRest.Share(0.5f))
    private val list = LazyListState()

    private val scrolled: Int
        get() = list.firstVisibleItemIndex * 60 + list.firstVisibleItemScrollOffset

    private fun show() {
        rule.setContent {
            CardSheet("Routes", isDocked = false, state, list = list) { room ->
                Box(Modifier.fillMaxWidth().height(40.dp).testTag("bar"))
                LazyColumn(Modifier.testTag("rows"), list, room.listEnd) {
                    items(60) { Box(Modifier.fillMaxWidth().height(60.dp)) }
                }
            }
        }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
    }

    /** From the screen's own corner, as the bar moves under the finger. */
    private fun moveBy(
        stepPx: Float,
        times: Int,
    ) = rule.onRoot().performTouchInput {
        repeat(times) { moveBy(Offset(0f, stepPx), delayMillis = 10) }
    }

    @Test
    fun aFlickUpIsAtItsEndsAtOnce() {
        show()
        rule.onNodeWithTag("rows").performTouchInput {
            down(Offset(centerX, 10f))
            repeat(6) { moveBy(Offset(0f, -10f), delayMillis = 10) }
            up()
        }
        repeat(4) { rule.mainClock.advanceTimeByFrame() }
        assertEquals(SheetRest.Full, state.rest)
        assertTrue(state.isFull)
        assertEquals(250f, scrolled.toFloat(), absoluteTolerance = 15f)
    }

    /** Up into the list, and back down by the same finger with speed to spare. */
    @Test
    fun aListThrownBackToItsTopFromTheBarBringsTheSheetDownToo() {
        show()
        val bar =
            rule
                .onNodeWithTag("bar")
                .fetchSemanticsNode()
                .boundsInRoot.center
        rule.onRoot().performTouchInput { down(bar) }
        moveBy(stepPx = -10f, times = 60)
        rule.mainClock.advanceTimeByFrame()
        assertTrue(scrolled > 60)
        moveBy(stepPx = 20f, times = 6)
        rule.onRoot().performTouchInput { up() }
        repeat(8) { rule.mainClock.advanceTimeByFrame() }
        assertEquals(0, scrolled)
        assertTrue(!state.isFull && state.isAtRest)
    }
}
