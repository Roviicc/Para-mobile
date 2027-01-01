package ph.para.app.design

import kotlin.test.Test
import kotlin.test.assertEquals

class FadesTest {
    @Test
    fun whatIsThereFromTheStartIsSimplyThere() {
        assertEquals(1f, Fades().next(isStill = false).value)
    }

    @Test
    fun whatTakesItsPlaceFadesInFromNothing() {
        val fades = Fades()
        fades.next(isStill = false)
        assertEquals(0f, fades.next(isStill = false).value)
    }

    @Test
    fun withNoAnimationsItIsThereAtOnce() {
        val fades = Fades()
        fades.next(isStill = true)
        assertEquals(1f, fades.next(isStill = true).value)
    }
}
