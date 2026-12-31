package ph.para.shared.data

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import ph.para.shared.model.BesideStop
import ph.para.shared.model.LineFile
import ph.para.shared.model.LinePass

/**
 * A direction's line file, from its JSON.
 *
 * A shape that is no line reads as no line, and stretches that can't be read as none: the map keeps
 * the overview, and the stretches are worked out again.
 *
 * @throws UnreadableFileException when the file is not the direction's own.
 */
internal fun readLineFile(
    file: JsonObject,
    directionId: String,
): LineFile {
    val schema = file["schema"]
    if (file["id"]?.textOrNull() != directionId ||
        (schema != null && schema.numberOrNull() == null)
    ) {
        throw UnreadableFileException("The line file is not direction $directionId's")
    }
    val line = file["shape"]?.let(::lineOrNull)
    return LineFile(line = line, pass = if (line == null) null else passOrNull(file))
}

/** The file's stretches, or null when any part of them can't be read. */
private fun passOrNull(file: JsonObject): LinePass? {
    val key = file["passKey"]?.textOrNull() ?: return null
    val stretches =
        (file["pass"] as? JsonArray)?.mapAllOrNull { stretch ->
            lngLatsOrNull(stretch)?.takeIf { it.size >= 2 }
        } ?: return null
    val besideField = file["beside"]
    val beside =
        if (besideField.isMissing()) {
            emptyList()
        } else {
            (besideField as? JsonArray)?.mapAllOrNull(::besideOrNull)
        }
    return beside
        ?.takeIf { it.size <= stretches.size }
        ?.let { LinePass(stretches = stretches, key = key, beside = it) }
}

private fun besideOrNull(element: JsonElement): BesideStop? {
    val row = element as? JsonObject ?: return null
    val id = row["id"]?.textOrNull()
    val fromM = row["from"]?.numberOrNull()
    val toM = row["to"]?.numberOrNull()
    if (id == null || fromM == null || toM == null) return null
    return BesideStop(hotspotId = id, fromM = fromM, toM = toM)
}
