package ph.para.shared.domain

import ph.para.shared.model.LngLat
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The website's own cases (kerb-test.mjs), a few hundred metres each way of a point. */
class KerbTest {
    private val at = LngLat(121.03, 14.64)
    private val north = LngLat(121.03, 14.643)
    private val south = LngLat(121.03, 14.637)
    private val east = LngLat(121.033, 14.64)
    private val west = LngLat(121.027, 14.64)

    private fun assertKerbFrom(
        from: LngLat,
        kerb: LngLat,
    ) = assertEquals(KERB_M, haversine(from, kerb), absoluteTolerance = 0.05)

    @Test
    fun goingNorthItIsEastOfTheLineAndGoingSouthWest() {
        val northbound = kerbOf(at, listOf(at, north), listOf(south, at))
        assertTrue(northbound.lng > at.lng)
        assertEquals(at.lat, northbound.lat, absoluteTolerance = 1e-7)
        assertKerbFrom(at, northbound)
        val southbound = kerbOf(at, listOf(at, south), listOf(north, at))
        assertTrue(southbound.lng < at.lng)
        assertKerbFrom(at, southbound)
    }

    @Test
    fun goingEastItIsSouthOfTheLineAndGoingWestNorth() {
        assertTrue(kerbOf(at, listOf(at, east), emptyList()).lat < at.lat)
        assertTrue(kerbOf(at, listOf(at, west), emptyList()).lat > at.lat)
    }

    @Test
    fun theOtherWayRoundIsBoardedFromTheOtherSide() {
        val papunta = kerbOf(at, listOf(at, north), listOf(south, at))
        val balikan = kerbOf(at, listOf(at, south), listOf(north, at))
        assertEquals(2 * KERB_M, haversine(papunta, balikan), absoluteTolerance = 0.05)
    }

    @Test
    fun withNothingAheadTheHeadingIsReadOffTheWayBehind() {
        val end = kerbOf(north, listOf(north), listOf(south, at, north))
        assertTrue(end.lng > north.lng)
    }

    @Test
    fun aPointTwiceInTheLineGivesNoHeadingOfItsOwn() {
        assertTrue(kerbOf(at, listOf(at, at, north), emptyList()).lng > at.lng)
    }

    @Test
    fun withNoHeadingAnywhereItIsThePointItself() {
        assertEquals(at, kerbOf(at, listOf(at), listOf(at)))
        assertEquals(at, kerbOf(at, emptyList(), emptyList()))
    }

    @Test
    fun atACornerItIsReadOffTheRoadOnEitherSide() {
        val kerb = kerbOf(at, listOf(at, east), listOf(south, at))
        assertTrue(kerb.lng > at.lng)
        assertTrue(kerb.lat < at.lat)
        assertKerbFrom(at, kerb)
    }

    /** A step of a metre aside, and then on north: it is still a northbound road. */
    @Test
    fun aKinkInTheLineDoesNotTurnIt() {
        val kinked = listOf(at, LngLat(121.02999, 14.640005), LngLat(121.02999, 14.643))
        val kerb = kerbOf(at, kinked, listOf(south, at))
        assertTrue(kerb.lng > at.lng)
        assertTrue(abs(kerb.lat - at.lat) * M_PER_DEG < 1.5)
    }
}
