package ph.para.app.shell

import ph.para.app.direction
import ph.para.shared.model.Line
import ph.para.shared.model.LineFile
import ph.para.shared.model.LngLat
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private val OVERVIEW = Line(listOf(LngLat(121.0, 14.6), LngLat(121.1, 14.5)))
private val FULL = Line(listOf(LngLat(121.0, 14.6), LngLat(121.05, 14.5), LngLat(121.1, 14.5)))

class OnFullLineTest {
    private val open = direction("a", OVERVIEW)
    private val full = LineFile(FULL, pass = null)

    @Test
    fun theOverviewDoesUntilTheFullLineIsRead() {
        assertEquals(OVERVIEW, onFullLine(open, LineState.Loading)?.line)
        assertEquals(OVERVIEW, onFullLine(open, LineState.Failed)?.line)
        assertEquals(FULL, onFullLine(open, LineState.Ready("a", full))?.line)
    }

    @Test
    fun aRouteNoLongerOnTheMapIsNotLit() {
        assertNull(onFullLine(direction = null, LineState.Ready("a", full)))
    }

    @Test
    fun theLineOfAnotherRouteIsNeverLit() {
        assertEquals(OVERVIEW, onFullLine(open, LineState.Ready("b", full))?.line)
    }
}
