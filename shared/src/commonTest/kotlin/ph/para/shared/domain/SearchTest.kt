package ph.para.shared.domain

import ph.para.shared.model.Confidence
import ph.para.shared.model.Direction
import ph.para.shared.model.Hotspot
import ph.para.shared.model.HotspotKind
import ph.para.shared.model.Line
import ph.para.shared.model.LngLat
import ph.para.shared.model.PublishedMap
import ph.para.shared.model.Route
import ph.para.shared.model.TransportMode
import kotlin.test.Test
import kotlin.test.assertEquals

class SearchTest {
    private val drawn = Line(listOf(LngLat(121.0, 14.6), LngLat(121.0, 14.7)))

    private fun hotspot(
        id: String,
        name: String,
        kind: HotspotKind = HotspotKind.Hintuan,
        aliases: List<String> = emptyList(),
    ) = Hotspot(
        id = id,
        name = name,
        informal = null,
        aliases = aliases,
        kind = kind,
        point = LngLat(121.0, 14.6),
        area = null,
        note = null,
        createdAt = "",
    )

    private fun direction(
        id: String,
        name: String,
        signboard: String? = null,
        end: String? = null,
        line: Line? = drawn,
    ) = Direction(
        id = id,
        routeId = name,
        name = null,
        originTerminal = null,
        destinationTerminal = null,
        line = line,
        reversed = false,
        confidence = Confidence.Drawn,
        route =
            Route(
                id = name,
                signboard = signboard,
                longName = null,
                mode = TransportMode.Jeepney,
                fareNote = null,
                headHotspotId = end,
                tailHotspotId = null,
                via = null,
                name = name,
            ),
    )

    private val search =
        MapSearch(
            PublishedMap(
                publishedAt = "",
                license = null,
                attribution = null,
                directions =
                    listOf(
                        direction("1", "Cubao – Pasig", end = "terminal"),
                        direction("2", "Cubao – Pasig", end = "terminal"),
                        direction("3", "Ayala – Pateros", signboard = "GUADALUPE"),
                        direction("4", "Cubao – Undrawn", line = null),
                        direction("5", "Cubao – Alabang").let {
                            it.copy(route = it.route.copy(mode = TransportMode.Bus))
                        },
                    ),
                hotspots =
                    listOf(
                        hotspot("box", "Farmers"),
                        hotspot("terminal", "Farmers", HotspotKind.Terminal, listOf("Araneta")),
                        hotspot("gate", "Araneta Gate"),
                    ),
                links = emptyList(),
                skipped = 0,
            ),
        )

    private fun routes(
        typed: String,
        picks: Set<ModePick> = emptySet(),
    ) = search.routes(typed, picks).map { it.name to it.directions.map(Direction::id) }

    private fun places(typed: String) =
        search.places(typed).map { it.label to it.hotspots.map(Hotspot::id) }

    @Test
    fun aRouteIsFoundOnceWithBothWaysAndOneNotDrawnIsNot() {
        val both = "Cubao – Pasig" to listOf("1", "2")
        assertEquals(listOf("Cubao – Alabang" to listOf("5"), both), routes("cubao"))
        assertEquals(listOf(both), routes("cubao", setOf(ModePick.Jeep)))
    }

    @Test
    fun aRouteIsFoundByItsSignboardAndByAnotherNameOfWhereItEnds() {
        assertEquals(listOf("3"), routes("guadalupe").single().second)
        assertEquals(listOf("1", "2"), routes("araneta").single().second)
    }

    @Test
    fun aPlaceIsFoundOnceWithEveryBoxAndOpensAtItsTerminal() {
        assertEquals(listOf("Farmers" to listOf("box", "terminal")), places("farmers"))
        assertEquals(
            "terminal",
            search
                .places("farmers")
                .single()
                .box.id,
        )
        assertEquals(
            "gate",
            search
                .places("gate")
                .single()
                .box.id,
        )
    }

    @Test
    fun theCloserMatchComesFirstThoughItIsByAnotherName() {
        assertEquals(listOf("Farmers", "Araneta Gate"), places("araneta").map { it.first })
    }

    @Test
    fun nothingTypedFindsNothing() {
        assertEquals(emptyList(), routes(" "))
        assertEquals(emptyList(), places(" "))
    }
}
