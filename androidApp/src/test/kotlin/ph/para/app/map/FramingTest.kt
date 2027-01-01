package ph.para.app.map

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FramingTest {
    @Test
    fun theMapIsLeftAloneUntilTheWholeIsAskedFor() {
        val framing = Framing()
        assertEquals(0, framing.asked)
        assertFalse(framing.isWhole)
    }

    @Test
    fun askedForAgainAfterAMoveItIsFramedAgain() {
        val framing = Framing()
        framing.ask()
        assertTrue(framing.isWhole)
        framing.leave()
        assertFalse(framing.isWhole)
        framing.ask()
        assertEquals(2, framing.asked)
    }
}
