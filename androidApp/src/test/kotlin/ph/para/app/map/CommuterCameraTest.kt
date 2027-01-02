package ph.para.app.map

import androidx.compose.ui.unit.dp
import ph.para.app.location.MapFollow
import ph.para.shared.model.LngLat
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private val HERE = LngLat(121.02, 14.6)
private val THERE = LngLat(121.021, 14.6)
private val LOW = MapRoom(bottom = 200.dp)

/** How the map goes to the commuter, and turns with them. */
class CommuterCameraTest {
    private var now = 0L
    private val camera = CommuterCamera(nowMs = { now })

    private fun northUp(
        at: LngLat = HERE,
        room: MapRoom = LOW,
    ) = CommuterView(at, MapFollow.NorthUp, heading = null, room)

    private fun facing(
        heading: Float?,
        at: LngLat = HERE,
    ) = CommuterView(at, MapFollow.Facing, heading, LOW)

    private fun map(
        zoom: Double = 17.0,
        bearing: Double = 0.0,
    ) = MapCamera(HERE, zoom, bearing, tilt = 20.0)

    @Test
    fun aTapTakesItsTimeAndAFixIsQuicker() {
        assertEquals(TO_COMMUTER_MS, camera.msTo(northUp()))
        assertEquals(FOLLOW_MS, camera.msTo(northUp(THERE)))
        assertEquals(TO_COMMUTER_MS, camera.msTo(facing(90f, THERE)))
        assertEquals(TO_COMMUTER_MS, camera.msTo(northUp(THERE)))
        assertEquals(TO_COMMUTER_MS, camera.msTo(northUp(THERE, MapRoom(bottom = 400.dp))))
    }

    @Test
    fun aTurnIsQuickButDoesNotHurryTheMoveItBends() {
        camera.msTo(facing(90f))
        now = 300
        assertEquals(TO_COMMUTER_MS - 300, camera.msTo(facing(94f)))
        now = 750
        assertEquals(TURN_MS, camera.msTo(facing(98f)))
        now = 5_000
        assertEquals(TURN_MS, camera.msTo(facing(102f)))
    }

    @Test
    fun itFacesTheWayThePhoneDoesAndThenPutsNorthUpAtTheirOwnZoom() {
        val first = camera.cameraOn(northUp(), map(zoom = 17.0, bearing = 30.0))
        assertEquals(MapCamera(HERE, zoom = 17.0), first)
        val turned = camera.cameraOn(facing(90f), map())
        assertEquals(MapCamera(HERE, STREETS_ZOOM, bearing = 90.0), turned)
        val back = camera.cameraOn(northUp(), map(zoom = STREETS_ZOOM, bearing = 90.0))
        assertEquals(MapCamera(HERE, zoom = 17.0), back)
    }

    @Test
    fun withTheHeadingLostItStaysTurnedAsItIs() {
        assertEquals(75.0, camera.cameraOn(facing(null), map(bearing = 75.0)).bearing)
    }

    @Test
    fun letGoItSetsOutAfresh() {
        camera.msTo(northUp())
        assertTrue(camera.isOnWay)
        assertFalse(camera.isAsked(northUp(THERE)))
        camera.leave(isLetGo = true)
        assertFalse(camera.isOnWay)
        assertTrue(camera.isAsked(northUp()))
        assertEquals(18.0, camera.cameraOn(northUp(), map(zoom = 18.0)).zoom)
    }

    /** As when they come back to the app in the middle of it, and the phone looks for them anew. */
    @Test
    fun aPlaceLostForAWhileTakesNothingFromTheirOwnZoom() {
        camera.msTo(northUp())
        camera.cameraOn(northUp(), map(zoom = 17.0))
        camera.msTo(facing(90f))
        camera.leave(isLetGo = false)
        assertTrue(camera.isAsked(facing(90f)))
        camera.cameraOn(facing(90f), map(zoom = STREETS_ZOOM))
        assertEquals(17.0, camera.cameraOn(northUp(), map(zoom = STREETS_ZOOM)).zoom)
    }
}
