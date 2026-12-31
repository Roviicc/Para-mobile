package ph.para.shared.data

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import ph.para.shared.model.Line
import ph.para.shared.model.LngLat

/** A `[lng, lat]` pair of two numbers and no more, or null. */
internal fun lngLatOrNull(element: JsonElement): LngLat? {
    val pair = element as? JsonArray ?: return null
    if (pair.size != 2) return null
    val lng = pair[0].numberOrNull()
    val lat = pair[1].numberOrNull()
    return if (lng == null || lat == null) null else LngLat(lng, lat)
}

/** A list of `[lng, lat]` pairs, or null when any of it is not one. */
internal fun lngLatsOrNull(element: JsonElement): List<LngLat>? =
    (element as? JsonArray)?.mapAllOrNull(::lngLatOrNull)

/** Every item read, or null when one can't be. */
internal fun <T, R : Any> List<T>.mapAllOrNull(read: (T) -> R?): List<R>? {
    val all = ArrayList<R>(size)
    for (item in this) all += read(item) ?: return null
    return all
}

/** The `coordinates` of a GeoJSON object of this type, or null when it is anything else. */
private fun coordinatesOf(
    element: JsonElement,
    type: String,
): JsonElement? =
    (element as? JsonObject)
        ?.takeIf { it["type"]?.textOrNull() == type }
        ?.get("coordinates")

internal fun lineOrNull(element: JsonElement): Line? =
    coordinatesOf(element, "LineString")?.let(::lngLatsOrNull)?.let(::Line)

internal object LineStringSerializer : ReadOnlySerializer<Line>("a LineString", ::lineOrNull)

internal object PointSerializer : ReadOnlySerializer<LngLat>("a Point", { element ->
    coordinatesOf(element, "Point")?.let(::lngLatOrNull)
})

internal object PolygonSerializer : ReadOnlySerializer<List<List<LngLat>>>("a Polygon", { element ->
    (coordinatesOf(element, "Polygon") as? JsonArray)?.mapAllOrNull(::lngLatsOrNull)
})
