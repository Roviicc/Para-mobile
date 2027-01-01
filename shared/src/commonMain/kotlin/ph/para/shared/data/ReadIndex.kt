package ph.para.shared.data

import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import ph.para.shared.domain.withDirections
import ph.para.shared.model.PublishedMap

/** A published file this build does not take. */
public sealed class RefusedFileException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)

/** The map, or the fares, were published for a newer version of the app. Only an update of the app reads it. */
public class MapTooNewException : RefusedFileException("The map is for a newer version of the app")

/** A file that is not what its address should hold. */
public class UnreadableFileException(
    message: String,
    cause: Throwable? = null,
) : RefusedFileException(message, cause)

/** A row this build can't read, and why. */
private class SkippedRow(
    val id: String?,
    val reason: String?,
)

private class Readable<T>(
    val rows: List<T>,
    val skipped: List<SkippedRow>,
) {
    val skippedIds: Set<String?> = skipped.mapTo(mutableSetOf()) { it.id }
}

/**
 * The index, from the file's JSON.
 *
 * A row this build can't read is left out with the links that point at it, not the whole map with
 * it: a vehicle or a kind of hotspot added since. The file is refused when it is not a map, when
 * it has another shape than this build's, and when it had directions and none can be read.
 *
 * @throws RefusedFileException when the file is refused.
 */
internal fun readIndexFile(file: JsonObject): PublishedMap {
    val publishedAt = file["published_at"]?.textOrNull() ?: throw notAMap("published_at")
    val variants = rowsOf(file, "variants")
    val stops = rowsOf(file, "stops")
    val stopLinks = rowsOf(file, "links")
    checkShape(file["schema"])

    val directions = readable(variants, DirectionRow.serializer(), DirectionRow::toDirection)
    if (variants.isNotEmpty() && directions.rows.isEmpty()) {
        val first = directions.skipped.first()
        throw UnreadableFileException(
            "The index has no direction this app can read: ${first.id}, ${first.reason}",
        )
    }
    val hotspots = readable(stops, HotspotRow.serializer(), HotspotRow::toHotspot)
    val links =
        readable(stopLinks, LinkRow.serializer(), LinkRow::toLink).rows.filter {
            it.directionId !in directions.skippedIds && it.hotspotId !in hotspots.skippedIds
        }
    return PublishedMap(
        publishedAt = publishedAt,
        license = optionalText(file, "license"),
        attribution = optionalText(file, "attribution"),
        directions = directions.rows,
        hotspots = withDirections(hotspots.rows, links),
        links = links,
        skipped = directions.skipped.size + hotspots.skipped.size + stopLinks.size - links.size,
    )
}

private fun notAMap(field: String) =
    UnreadableFileException("The index is not a published map: its $field can't be read")

private fun rowsOf(
    file: JsonObject,
    field: String,
): JsonArray = file[field] as? JsonArray ?: throw notAMap(field)

private fun checkShape(schema: JsonElement?) {
    // A file that does not say is the first shape, which no reader reads any more.
    val shape = schema?.numberOrNull() ?: 1.0
    if (shape > PublishedMapAddresses.INDEX_SCHEMA) throw MapTooNewException()
    if (shape != PublishedMapAddresses.INDEX_SCHEMA.toDouble()) {
        throw UnreadableFileException("The index has shape $shape, not this app's")
    }
}

private fun optionalText(
    file: JsonObject,
    field: String,
): String? =
    file[field]?.let {
        it.textOrNull() ?: throw UnreadableFileException("The index's $field is not text")
    }

private fun <Row, T> readable(
    rows: JsonArray,
    serializer: DeserializationStrategy<Row>,
    translate: (Row) -> T,
): Readable<T> {
    val read = ArrayList<T>(rows.size)
    val skipped = mutableListOf<SkippedRow>()
    for (row in rows) {
        try {
            read += translate(publishedJson.decodeFromJsonElement(serializer, row))
        } catch (error: IllegalArgumentException) {
            // A SerializationException is one too, and so is what a row's own `require` throws.
            skipped += SkippedRow(idOf(row), error.message)
        }
    }
    return Readable(read, skipped)
}

private fun idOf(row: JsonElement): String? = (row as? JsonObject)?.get("id")?.textOrNull()
