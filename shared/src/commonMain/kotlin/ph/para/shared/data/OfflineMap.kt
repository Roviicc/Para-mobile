package ph.para.shared.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.time.Instant

private const val SCHEMA = 1.0

/** A build's own name. Nothing else may become part of an address or of a path on the phone. */
private val FILE_NAME = Regex("[0-9A-Za-z][0-9A-Za-z._-]*[.]pmtiles")

/** Far more than the map will ever be, and not so much that a sum with it overflows. */
private const val MOST_BYTES = 1e9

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
    return try {
        publishedJson.decodeFromJsonElement(OfflineMapRow.serializer(), json).toMap()
    } catch (error: IllegalArgumentException) {
        // A SerializationException is one too, and so is what the row's own `require` throws.
        throw UnreadableFileException("The offline map's description can't be read", error)
    }
}

@Serializable
private data class OfflineMapRow(
    @Serializable(with = StrictNumber::class) val schema: Double,
    val file: String,
    @Serializable(with = StrictNumber::class) val bytes: Double,
    val sha256: String,
    @SerialName("built_at") val builtAt: String,
) {
    init {
        require(schema == SCHEMA) { "Another shape than this app's." }
        require(FILE_NAME.matches(file)) { "Not the name of a build." }
        require(SHA_256.matches(sha256)) { "Not a checksum." }
        require(bytes in 1.0..MOST_BYTES && bytes % 1 == 0.0) { "Not a number of bytes." }
    }

    // A date it can't read is an IllegalArgumentException.
    fun toMap(): OfflineMap = OfflineMap(file, bytes.toLong(), sha256, Instant.parse(builtAt))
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
