package ph.para.app.map

import kotlin.test.Test
import kotlin.test.assertEquals

class ClearlyNearestTest {
    @Test
    fun aLineMuchNearerThanTheRestIsTheOneMeant() =
        assertEquals(listOf("a"), clearlyNearest(mapOf("b" to 19.5f, "a" to 9f)))

    @Test
    fun linesAboutAsNearAreAllMeant() =
        assertEquals(listOf("a", "b"), clearlyNearest(mapOf("a" to 0f, "b" to 9f)))

    @Test
    fun oneLineIsTheOneAndNoneIsNone() {
        assertEquals(listOf("a"), clearlyNearest(mapOf("a" to 15f)))
        assertEquals(emptyList(), clearlyNearest(emptyMap()))
    }
}
