package ph.para.shared.domain

import ph.para.shared.model.LineFile
import ph.para.shared.model.LngLat
import ph.para.shared.parity.ParityMap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What a trip gives the map to draw, which no parity case asks. */
class TripTest {
    private val map = ParityMap.kept
    private val directions = map.published.directions.filter(::isDrawn)

    private fun tripOf(id: String) = Trip(map.fullLine(id), map.published)

    private fun lengthOf(line: List<LngLat>): Double = Track(line).lengthM

    /** A ride from one third of the way down a trip's rows to two thirds, and the trip. */
    private val rides: List<Pair<Trip, Ride>> =
        directions.mapNotNull { direction ->
            val trip = tripOf(direction.id)
            val rows = trip.timeline.between
            val start = rows.getOrNull(rows.size / 3)
            val end = rows.getOrNull(2 * rows.size / 3)
            if (start == null || end == null) return@mapNotNull null
            trip.ride(start.id, RideEnd.Row(end.id))?.let { trip to it }
        }

    @Test
    fun aRidesLineAndTheTwoBesideItAreTheWholeLine() {
        assertTrue(rides.size > 20, "${rides.size} rides")
        for ((trip, ride) in rides) {
            assertEquals(ride.metres, lengthOf(ride.ridden), 0.01, trip.direction.name)
            val whole = lengthOf(ride.before) + lengthOf(ride.ridden) + lengthOf(ride.rest)
            assertEquals(trip.lineM, whole, 1.1, trip.direction.name)
        }
    }

    @Test
    fun aRideRunsFromItsStartToItsEnd() {
        for ((trip, ride) in rides) {
            assertEquals(ride.from, ride.ridden.first(), trip.direction.name)
            assertEquals(ride.at, ride.ridden.last(), trip.direction.name)
        }
    }

    @Test
    fun aRideTurnedRoundIsTheSameLineBackwards() {
        val trip =
            tripOf(
                rides
                    .first { (trip) -> !trip.direction.route.isLoop }
                    .first.direction.id,
            )
        val last = trip.timeline.between.last()
        val there = assertNotNull(trip.ride(null, RideEnd.Row(last.id)))
        val back = assertNotNull(trip.ride(last.id, RideEnd.From))
        assertTrue(back.isBackwards)
        assertEquals(there.ridden, back.ridden.reversed())
    }

    @Test
    fun aTripNobodyDrewHasItsEndsAndNoRide() {
        val slot = ParityMap.madeUp.direction("carousel-back")
        val trip = Trip(slot, ParityMap.madeUp.published)
        assertEquals("PITX", trip.timeline.from?.label)
        assertEquals("Monumento", trip.timeline.to?.label)
        assertNull(trip.ride("ortigas", RideEnd.To))
        assertEquals(emptyList(), passStretches(slot, ParityMap.madeUp.published.hotspots))
    }

    @Test
    fun aDirectionWhoseFileHasNoLineKeepsItsOverview() {
        val direction = directions.first()
        val file = LineFile(line = null, pass = null)
        assertEquals(direction, withLineFile(direction, file))
    }
}
