package ph.para.app.offline

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import ph.para.app.EmptyActivity
import kotlin.test.Test
import kotlin.test.assertEquals

/** As long as Android waits for the second tap of a double tap. */
private const val DOUBLE_TAP_MS = 300L

/** The question before the offline map is removed, under a finger. */
@RunWith(RobolectricTestRunner::class)
class RemovalTest {
    @get:Rule(order = 0)
    val activity = EmptyActivity()

    @get:Rule(order = 1)
    val rule = createComposeRule()

    private var isRemoving by mutableStateOf(false)
    private var removed = 0

    private fun show() {
        rule.mainClock.autoAdvance = false
        rule.setContent { Removal(isRemoving, { isRemoving = it }, onRemove = { removed++ }) }
    }

    private fun boundsOf(words: String) =
        rule
            .onNodeWithText(words)
            .assertIsDisplayed()
            .fetchSemanticsNode()
            .boundsInRoot

    private fun tap(at: Offset) {
        rule.onRoot().performTouchInput { click(at) }
        rule.mainClock.advanceTimeByFrame()
    }

    @Test
    fun removeStandsClearOfTheButtonThatAskedForIt() {
        show()
        val asked = boundsOf("Remove offline map")
        tap(asked.center)
        rule.mainClock.advanceTimeBy(SECOND_TAP_MS)
        assertEquals(false, asked.overlaps(boundsOf("Remove")))
    }

    /** Where Remove does come under the finger, as large letters can have it. */
    @Test
    fun aSecondTapOnRemoveItselfRemovesNothing() {
        show()
        tap(boundsOf("Remove offline map").center)
        rule.mainClock.advanceTimeBy(DOUBLE_TAP_MS)
        val remove = boundsOf("Remove").center
        tap(remove)
        assertEquals(0, removed)
        assertEquals(true, isRemoving)
        // The same tap, later, is an answer.
        rule.mainClock.advanceTimeBy(SECOND_TAP_MS)
        tap(remove)
        assertEquals(1, removed)
    }

    @Test
    fun aTapThatTookItsTimeDoesWhatItSays() {
        show()
        tap(boundsOf("Remove offline map").center)
        rule.mainClock.advanceTimeBy(2 * SECOND_TAP_MS)
        rule.onNodeWithText("Cancel").performClick()
        rule.mainClock.advanceTimeByFrame()
        assertEquals(false, isRemoving)

        rule.onNodeWithText("Remove offline map").performClick()
        rule.mainClock.advanceTimeBy(2 * SECOND_TAP_MS)
        rule.onNodeWithText("Remove").performClick()
        assertEquals(1, removed)
    }
}
