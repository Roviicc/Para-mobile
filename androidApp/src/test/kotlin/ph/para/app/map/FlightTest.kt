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
        assertEquals(2167, freeFlightMs(here, 13.0, there, 16.0, PHONE_DP))
    }

    @Test
    fun aHopTakesAMoment() {
        val there = LngLat(lng = 121.001, lat = 14.6)
        assertEquals(130, freeFlightMs(here, 16.0, there, 16.0, PHONE_DP))
    }

    @Test
    fun straightDownItTakesAsLongAsTheZoom() {
        assertEquals(1220, flightMs(here, 13.0, here, 16.0, PHONE_DP))
        assertEquals(1, flightMs(here, 16.0, here, 16.0, PHONE_DP))
    }

    /** The website's own table, street to street on its phone. */
    @Test
    fun onlyAFarPlaceIsCutToTheLimit() {
        val metresADegree = 107_700.0
        val times =
            listOf(300, 1_000, 2_000, 4_000, 11_000, 28_000).map { metres ->
                val there = here.copy(lng = here.lng + metres / metresADegree)
                freeFlightMs(here, 16.0, there, 16.0, PHONE_DP) to
                    flightMs(here, 16.0, there, 16.0, PHONE_DP)
            }
        val (free, flown) = times.unzip()
        listOf(360, 1_070, 1_700, 2_500, 3_700, 4_800).zip(free).forEach { (website, app) ->
            assertEquals(website.toDouble(), app.toDouble(), absoluteTolerance = 60.0)
        }
        assertEquals(free.take(3) + listOf(2_000, 2_000, 2_000), flown)
    }
}
