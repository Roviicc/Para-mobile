package ph.para.shared.data

import kotlinx.serialization.json.jsonObject
import ph.para.shared.model.Bound
import ph.para.shared.model.Confidence
import ph.para.shared.model.Direction
import ph.para.shared.model.EntryPoint
import ph.para.shared.model.Hotspot
import ph.para.shared.model.HotspotKind
import ph.para.shared.model.HotspotLink
import ph.para.shared.model.Line
import ph.para.shared.model.LngLat
import ph.para.shared.model.PublishedMap
import ph.para.shared.model.Route
import ph.para.shared.model.TransportMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** One row of each kind with every field filled in, each with a value of its own. */
class ReadEveryFieldTest {
    private val file =
        """
        {
          "schema": 6, "published_at": "2026-12-31T00:00:00Z", "source_revisions": {"a": 1},
          "license": "ODbL-1.0", "attribution": "Para contributors",
          "variants": [{
            "id": "v", "route_id": "r", "direction_name": "Tala → Cubao",
            "origin_terminal": "origin", "destination_terminal": "destination",
            "overview": {"type": "LineString", "coordinates": [[121.01, 14.61], [121.02, 14.62]]},
            "reversed": true, "confidence": "verified", "metres": 1234.56,
            "signboards": ["one.svg", "two.svg"], "lane_side": -1,
            "route": {
              "id": "r", "signboard": "TALA", "long_name": "long", "mode": "lrt",
              "fare_note": "note", "head_stop_id": "head", "tail_stop_id": "tail",
              "via": "Zabarte", "name": "Cubao – Tala", "route_code": "LRT-1", "is_loop": false
            }
          }],
          "stops": [{
            "id": "s", "name": "written", "informal": "said", "aliases": ["other"],
            "kind": "terminal", "point": {"type": "Point", "coordinates": [121.03, 14.63]},
            "area": {"type": "Polygon", "coordinates": [[[1, 2], [3, 4], [5, 6], [1, 2]]]},
            "note": "a note", "created_at": "2026-10-14T03:12:11Z", "line": "MRT-3",
            "bound": "Westbound",
            "entry_points": [
              {"bound": "Both", "at": [121.04, 14.64]},
              {"bound": "Southbound", "at": [121.05, 14.65]}
            ]
          }],
          "links": [{"route_variant_id": "v", "stop_id": "s", "stop_sequence": 7}]
        }
        """

    @Test
    fun everyFieldOfTheIndexIsKept() {
        val expected =
            PublishedMap(
                publishedAt = "2026-12-31T00:00:00Z",
                license = "ODbL-1.0",
                attribution = "Para contributors",
                directions = listOf(direction),
                hotspots = listOf(hotspot),
                links = listOf(HotspotLink(directionId = "v", hotspotId = "s", sequence = 7.0)),
                skipped = 0,
            )
        assertEquals(expected, readIndexFile(assertNotNull(jsonOrNull(file)).jsonObject))
    }

    private val direction =
        Direction(
            id = "v",
            routeId = "r",
            name = "Tala → Cubao",
            originTerminal = "origin",
            destinationTerminal = "destination",
            line = Line(listOf(LngLat(121.01, 14.61), LngLat(121.02, 14.62))),
            reversed = true,
            confidence = Confidence.Verified,
            route =
                Route(
                    id = "r",
                    signboard = "TALA",
                    longName = "long",
                    mode = TransportMode.Lrt,
                    fareNote = "note",
                    headHotspotId = "head",
                    tailHotspotId = "tail",
                    via = "Zabarte",
                    name = "Cubao – Tala",
                    routeCode = "LRT-1",
                    isLoop = false,
                ),
            metres = 1234.56,
            signboards = listOf("one.svg", "two.svg"),
            laneSide = -1,
        )

    private val hotspot =
        Hotspot(
            id = "s",
            name = "written",
            informal = "said",
            aliases = listOf("other"),
            kind = HotspotKind.Terminal,
            point = LngLat(121.03, 14.63),
            area =
                listOf(
                    listOf(LngLat(1.0, 2.0), LngLat(3.0, 4.0), LngLat(5.0, 6.0), LngLat(1.0, 2.0)),
                ),
            note = "a note",
            createdAt = "2026-10-14T03:12:11Z",
            line = "MRT-3",
            bound = Bound.Westbound,
            entryPoints =
                listOf(
                    EntryPoint(bound = null, at = LngLat(121.04, 14.64)),
                    EntryPoint(bound = Bound.Southbound, at = LngLat(121.05, 14.65)),
                ),
            directionIds = setOf("v"),
        )
}
