package ph.para.app.shell

import ph.para.app.direction
import ph.para.shared.model.Line
import ph.para.shared.model.LngLat
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private val OVERVIEW = Line(listOf(LngLat(121.0, 14.6), LngLat(121.1, 14.5)))
private val FULL = Line(listOf(LngLat(121.0, 14.6), LngLat(121.05, 14.5), LngLat(121.1, 14.5)))

class LitLineTest {
    private val open = direction("a", OVERVIEW)

    @Test
    fun theOverviewDoesUntilTheFullLineIsRead() {
        assertEquals(OVERVIEW, litLine(open, LineState.Loading))
        assertEquals(OVERVIEW, litLine(open, LineState.Failed))
        assertEquals(FULL, litLine(open, LineState.Ready("a", FULL)))
    }

    @Test
    fun aRouteNoLongerOnTheMapIsNotLit() {
        assertNull(litLine(direction = null, LineState.Ready("a", FULL)))
    }

    @Test
    fun theLineOfAnotherRouteIsNeverLit() {
        assertEquals(OVERVIEW, litLine(open, LineState.Ready("b", FULL)))
    }
}
