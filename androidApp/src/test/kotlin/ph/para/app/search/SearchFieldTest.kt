package ph.para.app.search

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import ph.para.app.EmptyActivity
import kotlin.test.Test
import kotlin.test.assertEquals

/** A tap on the field takes its card all the way up, and a finger that drags the card by it does not. */
@RunWith(RobolectricTestRunner::class)
class SearchFieldTest {
    @get:Rule(order = 0)
    val activity = EmptyActivity()

    @get:Rule(order = 1)
    val rule = createComposeRule()

    private var taps = 0

    private fun show() =
        rule.setContent {
            val drag = rememberDraggableState {}
            Box(Modifier.draggable(drag, Orientation.Vertical)) {
                SearchField("SM", onType = {}, onTap = { taps++ }, onCancel = {})
            }
        }

    @Test
    fun aTapIsTold() {
        show()
        rule.onNodeWithContentDescription("Search").performTouchInput { click() }
        rule.waitForIdle()
        assertEquals(1, taps)
    }

    @Test
    fun aDragIsNot() {
        show()
        rule.onNodeWithContentDescription("Search").performTouchInput {
            swipeDown(startY = centerY, endY = centerY + 300)
        }
        rule.waitForIdle()
        assertEquals(0, taps)
    }
}
