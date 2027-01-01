package ph.para.shared.domain

import ph.para.shared.model.Bound
import ph.para.shared.model.Confidence
import ph.para.shared.model.Direction
import ph.para.shared.model.Hotspot
import ph.para.shared.model.HotspotKind
import ph.para.shared.model.Line
import ph.para.shared.model.LngLat
import ph.para.shared.model.PublishedMap
import ph.para.shared.model.Route
import ph.para.shared.model.TransportMode
import ph.para.shared.parity.ParityFares
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private val line = Line(listOf(LngLat(121.0, 14.6), LngLat(121.0, 14.7)))

class TripCardTest {
    private val hotspots =
        listOf(
            "a" to "Recto",
            "a2" to "recto ",
            "b" to "Baclaran",
            "c" to "Pasig",
        )

    private fun direction(
        id: String,
        name: String,
        from: String?,
        to: String?,
    ) = Direction(
        id = id,
        routeId = id,
        name = name,
        originTerminal = null,
        destinationTerminal = null,
        line = line,
        reversed = false,
        confidence = Confidence.Drawn,
        metres = 9_340.0,
        route =
            Route(
                id = id,
                signboard = null,
                longName = null,
                mode = TransportMode.Jeepney,
                fareNote = null,
                headHotspotId = from,
                tailHotspotId = to,
                via = null,
                name = name,
                isLoop = from == null,
            ),
    )

    private fun Direction.on(
        mode: TransportMode,
        code: String,
    ) = copy(route = route.copy(mode = mode, routeCode = code))

    private fun cardOf(
        opened: Direction,
        vararg others: Direction,
    ): TripCard {
        val map =
            PublishedMap(
                publishedAt = "",
                license = null,
                attribution = null,
                directions = listOf(opened) + others,
                hotspots = hotspots.map { (id, name) -> hotspot(id, name) },
                links = emptyList(),
                skipped = 0,
            )
        return tripCard(Trip(opened, map), map, ParityFares.published, date = "2027-01-01")
    }

    private fun hotspot(
        id: String,
        name: String,
    ) = Hotspot(
        id = id,
        name = name,
        informal = null,
        aliases = emptyList(),
        kind = HotspotKind.Terminal,
        point = LngLat(121.0, 14.6),
        area = null,
        note = null,
        createdAt = "",
    )

    private val jeep = direction("1", "Recto → Baclaran", "a", "b")

    @Test
    fun aJeepsTripSaysItsEndsLengthFareAndTime() {
        val card = cardOf(jeep)
        assertEquals("Recto" to "Baclaran", card.from to card.to)
        assertEquals("9.3km", card.distance)
        assertTrue(card.fare is RideFare.Pesos)
        assertTrue(card.estimate != null)
        assertNull(card.bound)
    }

    @Test
    fun onlyAnOtherWayThatIsDrawnCanBeTurnedTo() {
        val back = jeep.copy(id = "1b", reversed = true)
        assertEquals(back, cardOf(jeep, back).otherWay)
        val slot = cardOf(jeep, back.copy(line = null))
        assertNull(slot.otherWay)
        assertTrue(slot.hasOtherWay)
        assertFalse(cardOf(jeep).hasOtherWay)
    }

    @Test
    fun theOthersLeaveFromTheSamePlaceByAnyOfItsBoxesEachRouteOnce() {
        val pasig = direction("2", "Recto → Pasig", "a2", "c")
        val again = pasig.copy(id = "2b")
        val elsewhere = direction("3", "Pasig → Baclaran", "c", "b")
        assertEquals(listOf("Pasig"), cardOf(jeep, pasig, again, elsewhere).others.map { it.to })
    }

    @Test
    fun aTrainSaysItsBoundAndItsStationsCodes() {
        val mrt =
            direction("4", "North Avenue → Taft Avenue", "a", "b").on(TransportMode.Mrt, "MRT-3")
        val card = cardOf(mrt)
        assertEquals(Bound.Southbound, card.bound)
        assertEquals(Bound.Northbound, card.otherBound)
        assertEquals("YL01" to "YL13", card.fromCode to card.toCode)
    }

    @Test
    fun theFerryIsFreeAndSaysWhenItRuns() {
        val ferry =
            direction("5", "Pinagbuhatan → Escolta", "a", "b").on(TransportMode.Ferry, "PRFS")
        val card = cardOf(ferry)
        assertEquals(RideFare.Free, card.fare)
        assertEquals(LineNote.FerryHours, card.note)
    }

    @Test
    fun aLoopGoesRoundAndHasNoOtherWay() {
        val card = cardOf(direction("6", "UP - Ikot", from = null, to = null))
        assertEquals("UP - Ikot", card.loopName)
        assertFalse(card.hasOtherWay)
    }

    @Test
    fun itsEndsAreMarkedOnItsLineAndALoopHasNoEnd() {
        val map =
            PublishedMap(
                publishedAt = "",
                license = null,
                attribution = null,
                directions = listOf(jeep),
                hotspots = emptyList(),
                links = emptyList(),
                skipped = 0,
            )
        val trip = Trip(jeep, map)
        assertEquals(line.points.first() to line.points.last(), trip.startAt to trip.endAt)
        assertNull(Trip(direction("7", "Ikot", from = null, to = null), map).endAt)
        assertNull(Trip(jeep.copy(line = null), map).startAt)
    }
}
