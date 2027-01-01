package ph.para.app.published

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

class ShippedFaresTest {
    /** The core's own tests read and price from the other copy. */
    @Test
    fun theFaresInTheAppAreTheOnesTheCoreIsHeldTo() =
        assertEquals(
            File("../parity-fixtures/fare-file-published.json").readText(),
            File("src/main/assets/published/fares.v1.json").readText(),
        )
}
