package ph.para.app.map

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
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

private const val MAP = "map"

/** The map is not moved after the commuter under a finger, so that MapLibre can tell what it does. */
@RunWith(RobolectricTestRunner::class)
class FingerHoldTest {
    @get:Rule(order = 0)
    val activity = EmptyActivity()

    @get:Rule(order = 1)
    val rule = createComposeRule()

    private lateinit var hold: FingerHold
    private var downs = 0

    private fun show() {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            hold = rememberFingerHold(onDown = { downs++ })
            Box(Modifier.size(200.dp).testTag(MAP).heldBy(hold))
        }
        settle()
    }

    /** Long enough for whatever is to come of it. */
    private fun settle() {
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(500)
        rule.waitForIdle()
    }

    private val map get() = rule.onNodeWithTag(MAP)

    @Test
    fun aFingerHoldsItAtOnceAndUntilTheLastOneHasLifted() {
        show()
        assertFalse(hold.isHeld)
        map.performTouchInput { down(0, center) }
        assertTrue(hold.isHeld)
        map.performTouchInput { down(1, center + Offset(20f, 0f)) }
        map.performTouchInput { up(0) }
        settle()
        assertTrue(hold.isHeld)
        map.performTouchInput { up(1) }
        settle()
        assertFalse(hold.isHeld)
        assertEquals(1, downs)
    }

    /** MapLibre tells of a double tap only after the frame of its last lift. */
    @Test
    fun itIsHeldALittleLongerThanTheFinger() {
        show()
        map.performTouchInput { down(center) }
        rule.mainClock.advanceTimeByFrame()
        map.performTouchInput { up() }
        rule.mainClock.advanceTimeByFrame()
        assertTrue(hold.isHeld)
        settle()
        assertFalse(hold.isHeld)
    }
}
