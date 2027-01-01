package ph.para.app.map

import ph.para.shared.model.LngLat
import kotlin.math.cos
import kotlin.test.Test
import kotlin.test.assertEquals

class ClosestFrameTest {
    private val here = LngLat(121.05, 14.65)

    private fun framed(points: List<LngLat>) =
        noCloserThan(16.0, points, wideDp = 256.0, tallDp = 300.0)

    @Test
    fun whatIsWideOrTallEnoughIsFramedAsItIs() {
        val wide = listOf(here, here.copy(lng = 121.06))
        val tall = listOf(here, here.copy(lat = 14.66))
        assertEquals(wide, framed(wide))
        assertEquals(tall, framed(tall))
    }

    /** At zoom 16 the world is 2^25 dp wide, so 256 dp are 360 / 2^17 degrees. */
    @Test
    fun aShortWalkIsFramedWithTheRoomOfTheClosestZoom() {
        val (from, to) = framed(listOf(here, here.copy(lng = 121.0501)))
        assertEquals(360.0 / 131_072, to.lng - from.lng, absoluteTolerance = 1e-9)
        assertEquals(121.05005, (from.lng + to.lng) / 2, absoluteTolerance = 1e-9)
        assertEquals(14.65, (from.lat + to.lat) / 2, absoluteTolerance = 1e-5)
        // As many dp are fewer degrees of latitude, by its cosine, and north comes first.
        val tall = 360.0 * 300 / 256 / 131_072 * cos(Math.toRadians(14.65))
        assertEquals(tall, from.lat - to.lat, absoluteTolerance = 1e-7)
    }
}
