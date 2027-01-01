package ph.para.app.locator

import ph.para.shared.model.LngLat
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class GazeTest {
    private val here = LngLat(lng = 121.0, lat = 14.6)

    @Test
    fun itsEyesGoTheWayAPlaceIs() {
        val north = assertNotNull(gazeToward(here, LngLat(121.0, 14.7)))
        assertEquals(0f, north.x, absoluteTolerance = 0.01f)
        assertEquals(-3.5f, north.y, absoluteTolerance = 0.01f)
        val east = assertNotNull(gazeToward(here, LngLat(121.1, 14.6)))
        assertEquals(3.5f, east.x, absoluteTolerance = 0.01f)
    }

    @Test
    fun thereIsNothingToLookTowardWhereItIs() =
        assertNull(gazeToward(here, LngLat(121.00001, 14.6)))

    @Test
    fun aRouteIsLookedAtWhereItComesNearest() {
        val far = listOf(LngLat(121.5, 14.9), LngLat(121.4, 14.8))
        val near = listOf(LngLat(121.3, 14.7), LngLat(121.01, 14.61))
        assertEquals(LngLat(121.01, 14.61), nearestOn(listOf(far, near), here))
        val beside = listOf(LngLat(120.9, 14.61), LngLat(121.1, 14.61))
        val across = assertNotNull(nearestOn(listOf(beside), here))
        assertEquals(121.0, across.lng, absoluteTolerance = 0.0001)
        assertNull(nearestOn(emptyList(), here))
    }
}
