package ph.para.app.map

import ph.para.shared.model.LngLat
import kotlin.test.Test
import kotlin.test.assertEquals

private const val PHONE_DP = 844.0

/** The times are those that maplibre-gl's own sums give for the same flights. */
class FlightTest {
    private val here = LngLat(lng = 121.0, lat = 14.6)

    @Test
    fun aFlightAcrossTownTakesAsLongAsOnTheWeb() {
        val there = LngLat(lng = 121.05, lat = 14.65)
        assertEquals(2167, flightMs(here, 13.0, there, 16.0, PHONE_DP))
    }

    @Test
    fun aHopTakesAMoment() {
        val there = LngLat(lng = 121.001, lat = 14.6)
        assertEquals(130, flightMs(here, 16.0, there, 16.0, PHONE_DP))
    }

    @Test
    fun straightDownItTakesAsLongAsTheZoom() {
        assertEquals(1220, flightMs(here, 13.0, here, 16.0, PHONE_DP))
        assertEquals(1, flightMs(here, 16.0, here, 16.0, PHONE_DP))
    }
}
