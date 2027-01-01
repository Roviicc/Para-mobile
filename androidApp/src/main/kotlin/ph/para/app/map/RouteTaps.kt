package ph.para.app.map

import android.graphics.PointF
import android.graphics.RectF
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.geojson.Geometry
import org.maplibre.geojson.LineString
import org.maplibre.geojson.MultiLineString
import kotlin.math.hypot

/** How far from a line a finger still means it, as on the website. */
private const val REACHES_DP = 20f

/** A line this much nearer the finger than any other is the one that is meant. */
private const val CLEARLY_DP = 10f

/** The directions whose resting lines are under a finger, or the one it is clearly nearest. */
internal fun MapLibreMap.routesUnder(
    finger: PointF,
    pixelsPerDp: Float,
): List<String> {
    val reach = REACHES_DP * pixelsPerDp
    val box = RectF(finger.x - reach, finger.y - reach, finger.x + reach, finger.y + reach)
    val distances =
        queryRenderedFeatures(box, ROUTES)
            .mapNotNull { feature ->
                val id = feature.id()
                val away = feature.geometry()?.let { awayFrom(finger, it) }
                if (id == null || away == null) null else id to away / pixelsPerDp
            }.groupBy({ it.first }, { it.second })
            // A line is cut at each tile's edge, so one may come in pieces.
            .mapValues { (_, pieces) -> pieces.min() }
    return clearlyNearest(distances)
}

/** The nearest alone when it is clearly so, else every one of them. By id, in dp. */
internal fun clearlyNearest(distances: Map<String, Float>): List<String> {
    val (nearest, next) =
        distances.entries.sortedBy { it.value }.let {
            it.getOrNull(0) to
                it.getOrNull(1)
        }
    val isClear = nearest != null && next != null && next.value - nearest.value >= CLEARLY_DP
    return if (isClear) listOf(nearest.key) else distances.keys.toList()
}

/** Pixels from a finger to a line on the screen. Null for what is no line. */
private fun MapLibreMap.awayFrom(
    finger: PointF,
    geometry: Geometry,
): Float? {
    val lines =
        when (geometry) {
            is LineString -> listOf(geometry.coordinates())
            is MultiLineString -> geometry.coordinates()
            else -> emptyList()
        }
    return lines
        .flatMap { line ->
            line
                .map { projection.toScreenLocation(LatLng(it.latitude(), it.longitude())) }
                .zipWithNext { a, b -> awayFromStretch(finger, a, b) }
        }.minOrNull()
}

private fun awayFromStretch(
    finger: PointF,
    from: PointF,
    to: PointF,
): Float {
    val (dx, dy) = to.x - from.x to to.y - from.y
    val (x, y) = finger.x - from.x to finger.y - from.y
    val squared = dx * dx + dy * dy
    val along = if (squared > 0) ((x * dx + y * dy) / squared).coerceIn(0f, 1f) else 0f
    return hypot(x - along * dx, y - along * dy)
}
