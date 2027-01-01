package ph.para.app.sheet

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTestConfig
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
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

    @Test
    fun aFlickUpIsAtItsEndsAtOnce() {
        val state = SheetState(SheetRest.Share(0.5f))
        val list = LazyListState()
        rule.setContent {
            CardSheet("Routes", isDocked = false, state, list = list) {
                LazyColumn(state = list) {
                    items(60) { Box(Modifier.fillMaxWidth().height(60.dp)) }
                }
            }
        }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        rule.onNode(hasScrollAction()).performTouchInput {
            down(Offset(centerX, 10f))
            repeat(6) { moveBy(Offset(0f, -10f), delayMillis = 10) }
            up()
        }
        repeat(4) { rule.mainClock.advanceTimeByFrame() }
        assertEquals(SheetRest.Full, state.rest)
        assertTrue(state.isFull)
        val scrolled = list.firstVisibleItemIndex * 60 + list.firstVisibleItemScrollOffset
        assertEquals(250f, scrolled.toFloat(), absoluteTolerance = 15f)
    }
}
