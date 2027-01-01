package ph.para.shared.data

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.time.Instant

private const val SCHEMA = 1.0

/** A build's own name. Nothing else may become part of an address or of a path on the phone. */
private val FILE_NAME = Regex("[0-9A-Za-z][0-9A-Za-z._-]*[.]pmtiles")
private val SHA_256 = Regex("[0-9a-f]{64}")

/**
 * The whole of Metro Manila's map as the tiles server has it now.
 *
 * @property bytes how large the download is.
 * @property sha256 what the file has to add up to, in lower-case hex.
 */
public data class OfflineMap(
    val file: String,
    val bytes: Long,
    val sha256: String,
    val builtAt: Instant,
)

/** @throws RefusedFileException when it is for a newer app, or can't be read. */
internal fun readOfflineMap(json: JsonObject): OfflineMap {
    val shape = json["schema"]?.numberOrNull()
    if (shape != null && shape > SCHEMA) throw MapTooNewException()
    val file = json["file"]?.textOrNull()?.takeIf(FILE_NAME::matches)
    val bytes = json["bytes"]?.numberOrNull()?.takeIf { it >= 1 && it % 1 == 0.0 }
    val sha256 = json["sha256"]?.textOrNull()?.takeIf(SHA_256::matches)
    val builtAt = json["built_at"]?.textOrNull()?.let(Instant::parseOrNull)
    val map =
        if (shape != SCHEMA || file == null || bytes == null || sha256 == null || builtAt == null) {
            null
        } else {
            OfflineMap(file, bytes.toLong(), sha256, builtAt)
        }
    return map ?: throw UnreadableFileException("The offline map's description can't be read")
}

/** As [readOfflineMap] reads it, to be kept beside the file. */
internal fun OfflineMap.toJson(): String =
    buildJsonObject {
        put("schema", SCHEMA.toInt())
        put("file", file)
        put("bytes", bytes)
        put("sha256", sha256)
        put("built_at", builtAt.toString())
    }.toString()

/** A description kept on the phone, or null when this build can't read it. */
internal fun keptOfflineMapOrNull(text: String): OfflineMap? =
    try {
        (jsonOrNull(text) as? JsonObject)?.let(::readOfflineMap)
    } catch (_: RefusedFileException) {
        null
    }
