package ph.para.app.map

import kotlin.test.Test
import kotlin.test.assertEquals

/** The website's own numbers, from its map's layers. */
class RouteWidthsTest {
    private fun stopsOf(width: List<Pair<Double, Double>>) = width.map { (zoom, dp) -> zoom to dp }

    @Test
    fun aLitLineIsAsWideAsTheWebsites() {
        val website = listOf(10.0 to 4.8, 16.0 to 8.0324, 18.0 to 9.0381, 20.0 to 13.0)
        stopsOf(litStops).zip(website).forEach { (app, web) ->
            assertEquals(web.first, app.first)
            assertEquals(web.second, app.second, absoluteTolerance = 0.001)
        }
    }
}
