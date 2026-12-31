package ph.para.shared.parity

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import ph.para.shared.model.Direction
import ph.para.shared.model.Hotspot
import ph.para.shared.model.HotspotLink
import ph.para.shared.model.LngLat
import ph.para.shared.model.PublishedMap
import ph.para.shared.model.Route
import ph.para.shared.model.TransportMode

/*
 * The core's types written as the website's own code holds them, to compare with its answers.
 */

internal fun json(at: LngLat): JsonArray =
    JsonArray(listOf(JsonPrimitive(at.lng), JsonPrimitive(at.lat)))

private fun json(points: List<LngLat>): JsonArray = JsonArray(points.map(::json))

private fun geometry(
    type: String,
    coordinates: JsonArray,
): JsonObject =
    buildJsonObject {
        put("type", type)
        put("coordinates", coordinates)
    }

internal fun lineString(points: List<LngLat>?): JsonElement =
    points?.let { geometry("LineString", json(it)) } ?: JsonNull

internal val TransportMode.inFile: String
    get() =
        when (this) {
            TransportMode.Jeepney -> "jeepney"
            TransportMode.EJeepney -> "e_jeepney"
            TransportMode.UvExpress -> "uv_express"
            TransportMode.Bus -> "bus"
            TransportMode.P2p -> "p2p"
            TransportMode.Tricycle -> "tricycle"
            TransportMode.Lrt -> "lrt"
            TransportMode.Mrt -> "mrt"
            TransportMode.Ferry -> "ferry"
            TransportMode.Busway -> "busway"
        }

internal fun json(map: PublishedMap): JsonObject =
    buildJsonObject {
        put("publishedAt", map.publishedAt)
        put("license", map.license)
        put("attribution", map.attribution)
        put("directions", JsonArray(map.directions.map(::json)))
        put("hotspots", JsonArray(map.hotspots.map(::json)))
        put("links", JsonArray(map.links.map(::json)))
    }

private fun json(direction: Direction): JsonObject =
    buildJsonObject {
        put("id", direction.id)
        put("routeId", direction.routeId)
        put("name", direction.name)
        put("originTerminal", direction.originTerminal)
        put("destinationTerminal", direction.destinationTerminal)
        put("shape", lineString(direction.line?.points))
        put("reversed", direction.reversed)
        put("confidence", direction.confidence.name.lowercase())
        put("route", json(direction.route))
        put("metres", direction.metres)
        if (direction.signboards.isNotEmpty()) {
            putJsonArray("signboards") { direction.signboards.forEach { add(JsonPrimitive(it)) } }
        }
        if (direction.laneSide != 1) put("laneSide", direction.laneSide)
    }

private fun json(route: Route): JsonObject =
    buildJsonObject {
        put("id", route.id)
        put("signboard", route.signboard)
        put("longName", route.longName)
        put("mode", route.mode.inFile)
        put("fareNote", route.fareNote)
        put("headHotspotId", route.headHotspotId)
        put("tailHotspotId", route.tailHotspotId)
        put("via", route.via)
        put("name", route.name)
        put("routeCode", route.routeCode)
        if (route.isLoop) put("isLoop", true)
    }

private fun json(hotspot: Hotspot): JsonObject =
    buildJsonObject {
        put("id", hotspot.id)
        put("name", hotspot.name)
        put("informal", hotspot.informal)
        putJsonArray("aliases") { hotspot.aliases.forEach { add(JsonPrimitive(it)) } }
        put("kind", hotspot.kind.name.lowercase())
        put("point", geometry("Point", json(hotspot.point)))
        put(
            "area",
            hotspot.area?.let { geometry("Polygon", JsonArray(it.map(::json))) } ?: JsonNull,
        )
        put("note", hotspot.note)
        put("createdAt", hotspot.createdAt)
        put("line", hotspot.line)
        put("bound", hotspot.bound?.name)
        putEntryPoints(hotspot)
        hotspot.directionIds?.let { ids ->
            putJsonArray("directionIds") { ids.forEach { add(JsonPrimitive(it)) } }
        }
    }

private fun JsonObjectBuilder.putEntryPoints(hotspot: Hotspot) {
    val entryPoints = hotspot.entryPoints ?: return
    putJsonArray("entryPoints") {
        entryPoints.forEach { entry ->
            add(
                buildJsonObject {
                    put("bound", entry.bound?.name ?: "Both")
                    put("at", json(entry.at))
                },
            )
        }
    }
}

private fun json(link: HotspotLink): JsonObject =
    buildJsonObject {
        put("directionId", link.directionId)
        put("hotspotId", link.hotspotId)
        put("sequence", link.sequence)
    }

/** Without its null fields: the website leaves out a field the file does not have. */
internal fun withoutNulls(element: JsonElement): JsonElement =
    when (element) {
        is JsonObject -> {
            JsonObject(
                element.filterValues { it !is JsonNull }.mapValues { withoutNulls(it.value) },
            )
        }

        is JsonArray -> {
            JsonArray(element.map(::withoutNulls))
        }

        else -> {
            element
        }
    }
