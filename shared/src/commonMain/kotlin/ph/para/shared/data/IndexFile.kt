package ph.para.shared.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import ph.para.shared.model.Bound
import ph.para.shared.model.Confidence
import ph.para.shared.model.Direction
import ph.para.shared.model.EntryPoint
import ph.para.shared.model.Hotspot
import ph.para.shared.model.HotspotKind
import ph.para.shared.model.HotspotLink
import ph.para.shared.model.Line
import ph.para.shared.model.LngLat
import ph.para.shared.model.Route
import ph.para.shared.model.TransportMode

/*
 * The index's rows as the file writes them, in the database's words, and each one's translation to
 * the glossary's. A field with no default must be there, even when it may be null.
 */

@Serializable
internal enum class ModeInFile(
    val mode: TransportMode,
) {
    @SerialName("jeepney")
    Jeepney(TransportMode.Jeepney),

    @SerialName("e_jeepney")
    EJeepney(TransportMode.EJeepney),

    @SerialName("uv_express")
    UvExpress(TransportMode.UvExpress),

    @SerialName("bus")
    Bus(TransportMode.Bus),

    @SerialName("p2p")
    P2p(TransportMode.P2p),

    @SerialName("tricycle")
    Tricycle(TransportMode.Tricycle),

    @SerialName("lrt")
    Lrt(TransportMode.Lrt),

    @SerialName("mrt")
    Mrt(TransportMode.Mrt),

    @SerialName("ferry")
    Ferry(TransportMode.Ferry),

    @SerialName("busway")
    Busway(TransportMode.Busway),
}

@Serializable
internal enum class ConfidenceInFile(
    val confidence: Confidence,
) {
    @SerialName("drawn")
    Drawn(Confidence.Drawn),

    @SerialName("verified")
    Verified(Confidence.Verified),
}

@Serializable
internal enum class KindInFile(
    val kind: HotspotKind,
) {
    @SerialName("terminal")
    Terminal(HotspotKind.Terminal),

    @SerialName("hintuan")
    Hintuan(HotspotKind.Hintuan),
}

@Serializable
internal data class RouteRow(
    val id: String,
    val signboard: String?,
    @SerialName("long_name") val longName: String?,
    val mode: ModeInFile,
    @SerialName("fare_note") val fareNote: String?,
    @SerialName("head_stop_id") val headStopId: String?,
    @SerialName("tail_stop_id") val tailStopId: String?,
    val via: String?,
    val name: String,
    @SerialName("route_code") val routeCode: String? = null,
    @SerialName("is_loop")
    @Serializable(with = StrictBoolean::class)
    val isLoop: Boolean = false,
) {
    init {
        val hasEndsOfItsKind =
            if (isLoop) {
                headStopId == null && tailStopId == null
            } else {
                headStopId != null && tailStopId != null
            }
        require(hasEndsOfItsKind) { "A loop has no ends; any other route has both." }
    }

    fun toRoute(): Route =
        Route(
            id = id,
            signboard = signboard,
            longName = longName,
            mode = mode.mode,
            fareNote = fareNote,
            headHotspotId = headStopId,
            tailHotspotId = tailStopId,
            via = via,
            name = name,
            routeCode = routeCode,
            isLoop = isLoop,
        )
}

@Serializable
internal data class DirectionRow(
    val id: String,
    @SerialName("route_id") val routeId: String,
    @SerialName("direction_name") val directionName: String?,
    @SerialName("origin_terminal") val originTerminal: String?,
    @SerialName("destination_terminal") val destinationTerminal: String?,
    @Serializable(with = LineStringSerializer::class)
    val overview: Line? = null,
    @Serializable(with = StrictBoolean::class)
    val reversed: Boolean,
    val confidence: ConfidenceInFile,
    val route: RouteRow,
    @Serializable(with = StrictNumber::class)
    val metres: Double? = null,
    val signboards: List<String> = emptyList(),
    @SerialName("lane_side") val laneSide: JsonElement? = null,
) {
    fun toDirection(): Direction =
        Direction(
            id = id,
            routeId = routeId,
            name = directionName,
            originTerminal = originTerminal,
            destinationTerminal = destinationTerminal,
            line = overview,
            reversed = reversed,
            confidence = confidence.confidence,
            route = route.toRoute(),
            metres = metres,
            signboards = signboards,
            laneSide = laneSideOf(laneSide),
        )
}

/** A side that can't be read is the usual one: the row stays. */
private fun laneSideOf(element: JsonElement?): Int = if (element?.numberOrNull() == -1.0) -1 else 1

@Serializable
internal data class HotspotRow(
    val id: String,
    val name: String,
    val informal: String?,
    val aliases: List<String>,
    val kind: KindInFile,
    @Serializable(with = PointSerializer::class)
    val point: LngLat,
    @Serializable(with = PolygonSerializer::class)
    val area: List<List<LngLat>>?,
    val note: String?,
    @SerialName("created_at") val createdAt: String,
    val line: String? = null,
    val bound: JsonElement? = null,
    @SerialName("entry_points") val entryPoints: JsonElement? = null,
) {
    fun toHotspot(): Hotspot =
        Hotspot(
            id = id,
            name = name,
            informal = informal,
            aliases = aliases,
            kind = kind.kind,
            point = point,
            area = area,
            note = note,
            createdAt = createdAt,
            line = line,
            // A bound or an entrance that can't be read drops the field. The box stays on the map.
            bound = bound?.let(::boundOrNull),
            entryPoints = (entryPoints as? JsonArray)?.mapAllOrNull(::entryPointOrNull),
        )
}

private fun boundOrNull(element: JsonElement): Bound? =
    Bound.entries.find { it.name == element.textOrNull() }

private fun entryPointOrNull(element: JsonElement): EntryPoint? {
    val row = element as? JsonObject ?: return null
    val at = row["at"]?.let(::lngLatOrNull) ?: return null
    val bound = row["bound"] ?: return null
    if (bound.textOrNull() == "Both") return EntryPoint(bound = null, at = at)
    return boundOrNull(bound)?.let { EntryPoint(it, at) }
}

@Serializable
internal data class LinkRow(
    @SerialName("route_variant_id") val routeVariantId: String,
    @SerialName("stop_id") val stopId: String,
    @SerialName("stop_sequence")
    @Serializable(with = StrictNumber::class)
    val stopSequence: Double,
) {
    fun toLink(): HotspotLink =
        HotspotLink(
            directionId = routeVariantId,
            hotspotId = stopId,
            sequence = stopSequence,
        )
}
