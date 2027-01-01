package ph.para.app.map

import ph.para.shared.model.LngLat
import kotlin.math.pow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val TALL = 844.0

class SheetCameraTest {
    private val size = MapSize(wide = 390.0, tall = TALL)
    private val north = LngLat(121.0, 14.7)
    private val trip = listOf(north, LngLat(121.03, 14.5))

    private fun camera(
        middle: LngLat,
        zoom: Double,
        above: Double,
    ) = SheetCamera(MapCamera(middle, zoom), above)

    private fun zoomOf(
        framed: FramedTrip,
        above: Double,
    ) = cameraOn(framed, size, above, MapCamera.MetroManila).camera.zoom

    @Test
    fun aCameraOffItsSubjectStartsWhereItStandsAndClosesTheGapInTime() {
        val from = camera(LngLat(121.0, 14.5), zoom = 14.0, above = 0.0)
        val to = camera(LngLat(121.25, 14.25), zoom = 13.0, above = 410.0)
        val gap = CameraGap(from, to)
        val first = gap.before(to, leftToCatchUp(0))
        assertEquals(from.camera, first.camera)
        assertEquals(from.above, first.above)
        val last = gap.before(to, leftToCatchUp(250))
        assertEquals(to.camera, last.camera)
        assertEquals(to.above, last.above)
        assertEquals(0.25, leftToCatchUp(125))
        assertEquals(0.0, leftToCatchUp(2_500))
    }

    @Test
    fun aSheetLetDownBeforeTheCameraHasCaughtUpLeavesNoRoomBelowNought() {
        val at = LngLat(121.0, 14.5)
        val gap = CameraGap(camera(at, 14.0, above = 0.0), camera(at, 14.0, above = 390.0))
        assertEquals(0.0, gap.before(camera(at, 14.0, above = 100.0), left = 1.0).above)
    }

    @Test
    fun aTripIsFittedUpTo70PercentOfTheMapAndKeepsItsSizeAboveThat() {
        val framed = framedTrip(trip, size, above = 100.0)
        assertTrue(zoomOf(framed, 100.0) > zoomOf(framed, 400.0))
        assertTrue(zoomOf(framed, 400.0) > zoomOf(framed, 590.0))
        val held = zoomOf(framed, TALL * 0.7)
        assertEquals(held, zoomOf(framed, 700.0))
        assertEquals(held, zoomOf(framed, TALL))
    }

    @Test
    fun aTripFramedAboveAHigherSheetKeepsThatSize() {
        val framed = framedTrip(trip, size, above = 680.0)
        assertTrue(zoomOf(framed, 680.0) < zoomOf(framed, TALL * 0.7))
        assertEquals(zoomOf(framed, 680.0), zoomOf(framed, 820.0))
    }

    @Test
    fun withOnlyAStripLeftATripIsFramedAsAboveASheetAt70Percent() {
        val framed = framedTrip(trip, size, above = 820.0)
        assertEquals(zoomOf(framed, TALL * 0.7), zoomOf(framed, 820.0))
    }

    @Test
    fun aTripHas48DpRoundIt() {
        val at = cameraOn(framedTrip(trip, size, 344.0), size, 344.0, MapCamera.MetroManila)
        val map = LevelMap(at.camera, at.above, size)
        // As tall as it is, it ends this far from the top and from the sheet.
        assertEquals(48f, map.screenOf(north).y, absoluteTolerance = 0.5f)
        assertEquals(500f - 48f, map.screenOf(trip.last()).y, absoluteTolerance = 0.5f)
    }

    @Test
    fun aShortWalkIsComeNoCloserToThanZoom16() {
        val walk = listOf(north, north.copy(lng = 121.0001))
        assertEquals(16.0, zoomOf(framedTrip(walk, size, above = 300.0), 300.0))
        assertEquals(16.0, zoomOf(framedTrip(listOf(north), size, above = 300.0), 300.0))
    }

    /** At zoom 10 the world is 2^19 dp wide. */
    @Test
    fun aTurnedMapHasTheBoxLieAcrossIt() {
        val wide = 360 * 256 / 2.0.pow(19)
        val box = boxOf(listOf(LngLat(121.0, 0.0), LngLat(121.0 + wide, 0.0)))
        val room = MapSize(wide = 256.0, tall = 512.0)
        assertEquals(10.0, box.zoomIn(room, bearing = 0.0), absoluteTolerance = 1e-6)
        assertEquals(11.0, box.zoomIn(room, bearing = 90.0), absoluteTolerance = 1e-6)
    }

    @Test
    fun aCardThatClosesGivesTheMapBackAsItFoundIt() {
        // Opened at 374, raised to the top, and closed to the low cards.
        assertEquals(374.0, givenBack(openedAt = 374.0, from = 748.0, covered = 80.0))
        // Never raised, or with what is under it as high: nothing moves.
        assertEquals(374.0, givenBack(openedAt = 374.0, from = 374.0, covered = 80.0))
        assertEquals(748.0, givenBack(openedAt = 374.0, from = 748.0, covered = 748.0))
        // Lowered: as near as the two heights come.
        assertEquals(80.0, givenBack(openedAt = 374.0, from = 30.0, covered = 80.0))
    }
}
