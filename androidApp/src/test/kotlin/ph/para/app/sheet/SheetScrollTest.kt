package ph.para.app.sheet

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import ph.para.app.EmptyActivity
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val FAR_PX = 400f

/** A list in a sheet, scrolled by a finger and by TalkBack. */
@RunWith(RobolectricTestRunner::class)
class SheetScrollTest {
    @get:Rule(order = 0)
    val activity = EmptyActivity()

    @get:Rule(order = 1)
    val rule = createComposeRule()

    private val state = SheetState(SheetRest.Share(0.5f))
    private val list = LazyListState()

    private fun show() {
        rule.setContent {
            CardSheet("Routes", isDocked = false, state, list = list) {
                LazyColumn(state = list) {
                    items(count = 40) { Box(Modifier.fillMaxWidth().height(60.dp)) }
                }
            }
        }
        rule.waitForIdle()
    }

    private fun rows() = rule.onNode(hasScrollAction())

    private fun scrollAsTalkBack(byPx: Float) {
        rows().performSemanticsAction(SemanticsActions.ScrollBy) { scroll -> scroll(0f, byPx) }
        rule.waitForIdle()
    }

    @Test
    fun talkBackScrollsTheListAndLeavesTheSheetAtItsRest() {
        show()
        scrollAsTalkBack(FAR_PX)
        assertEquals(state.restingDp, state.shownDp)
        assertTrue(list.firstVisibleItemIndex > 0)
        // Back past the top of the list, too.
        scrollAsTalkBack(-3 * FAR_PX)
        assertEquals(state.restingDp, state.shownDp)
        assertEquals(0, list.firstVisibleItemIndex)
    }

    @Test
    fun aFingerOnTheListRaisesTheSheetBeforeTheListScrolls() {
        show()
        rows().performTouchInput {
            down(center)
            repeat(4) { moveBy(Offset(0f, -20f)) }
        }
        rule.waitForIdle()
        assertTrue(state.shownDp > state.restingDp)
        assertEquals(0, list.firstVisibleItemIndex)
        assertEquals(0, list.firstVisibleItemScrollOffset)
        rows().performTouchInput { up() }
        rule.waitForIdle()
        assertEquals(state.restingDp, state.shownDp)
    }

    /** Its last move and its lift come at once, before the list has heard of the move. */
    @Test
    fun aQuickFlickOnTheListThrowsTheSheet() {
        show()
        rows().performTouchInput {
            down(center)
            repeat(3) { moveBy(Offset(0f, -40f), delayMillis = 10) }
            up()
        }
        rule.waitForIdle()
        // All the way, and the list goes on with what is left of its speed.
        assertEquals(SheetRest.Full, state.rest)
        assertTrue(list.firstVisibleItemIndex > 0)
    }

    /** The finger's flag must not outlive it, or TalkBack's next scroll would move the sheet. */
    @Test
    fun afterAFingerTalkBackStillLeavesTheSheetAlone() {
        show()
        rows().performTouchInput {
            down(center)
            up()
        }
        rule.waitForIdle()
        scrollAsTalkBack(FAR_PX)
        assertEquals(state.restingDp, state.shownDp)
        assertTrue(list.firstVisibleItemIndex > 0)
    }

    /** The phone hands over the last moves together with the lift, and slowly as they came. */
    @Test
    fun aSlowLiftGivesItsLastMovesToTheSheetAndNotToTheList() {
        show()
        rule.mainClock.autoAdvance = false
        rows().performTouchInput { down(center) }
        rule.mainClock.advanceTimeByFrame()
        repeat(3) {
            rows().performTouchInput { moveBy(Offset(0f, -20f), delayMillis = 100) }
            rule.mainClock.advanceTimeByFrame()
        }
        rows().performTouchInput {
            moveBy(Offset(0f, -20f), delayMillis = 100)
            moveBy(Offset(0f, -20f), delayMillis = 100)
            up()
        }
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        assertTrue(state.rest is SheetRest.Share)
        assertEquals(0, list.firstVisibleItemIndex)
        assertEquals(0, list.firstVisibleItemScrollOffset)
    }
}
