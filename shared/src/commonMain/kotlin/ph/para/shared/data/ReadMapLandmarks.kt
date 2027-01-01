package ph.para.shared.data

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import ph.para.shared.model.LandmarkKind
import ph.para.shared.model.LngLat
import ph.para.shared.model.MapLandmark

private const val SCHEMA = 1.0

private val KINDS =
    mapOf(
        "airport" to LandmarkKind.Airport,
        "airport-terminal" to LandmarkKind.AirportTerminal,
        "mall" to LandmarkKind.Mall,
        "university" to LandmarkKind.University,
        "hospital" to LandmarkKind.Hospital,
        "park" to LandmarkKind.Park,
    )

/**
 * The map's landmarks, from their file's JSON.
 *
 * @throws UnreadableFileException when any row can't be read, as the contract has it for this file.
 */
internal fun readMapLandmarks(file: JsonObject): List<MapLandmark> {
    val rows =
        (file["landmarks"] as? JsonArray)?.takeIf {
            file["schema"]?.numberOrNull() == SCHEMA
        }
    return rows?.mapAllOrNull(::landmarkOrNull)
        ?: throw UnreadableFileException("The landmarks' file can't be read")
}

/** A row is its OpenStreetMap id, kind, longitude, latitude, first zoom, hectares and name. */
private fun landmarkOrNull(element: JsonElement): MapLandmark? {
    val row = (element as? JsonArray)?.takeIf { it.size == ROW_SIZE } ?: return null
    val kind = KINDS[row[1].textOrNull()]
    val numbers = row.subList(2, ROW_SIZE - 1).mapNotNull { it.numberOrNull() }
    val name = row.last().textOrNull()
    if (kind == null || numbers.size != NUMBERS || name == null) return null
    val (lng, lat) = numbers
    val (fromZoom, areaHa) = numbers.drop(2)
    return MapLandmark(kind, LngLat(lng, lat), fromZoom, areaHa, name)
}

private const val ROW_SIZE = 7
private const val NUMBERS = 4
