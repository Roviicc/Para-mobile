package ph.para.app.map

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PopTest {
    @Test
    fun aMarkGrowsFromTwoFifthsAndNothing() {
        assertEquals(0.4f, Pop.of(0f).scale)
        assertEquals(0f, Pop.of(0f).opacity)
        assertEquals(0f, Pop.of(-60f).opacity)
    }

    @Test
    fun itIsWholeWhenItsTimeIsUp() {
        assertEquals(1f, Pop.of(200f).scale)
        assertEquals(1f, Pop.of(200f).opacity)
        assertEquals(1f, Pop.of(POPPED_MS - STOP_NAMES_WAIT_MS).scale)
    }

    @Test
    fun itComesFastAndSettles() = assertTrue(Pop.of(100f).opacity > 0.9f)
}
