package ph.para.app.map

import android.graphics.PointF
import android.graphics.RectF
import org.maplibre.android.maps.MapLibreMap

/** How far from a line a finger still means it: first close by, then as far as the website reaches. */
private val REACHES_DP = listOf(8f, 20f)

/** The directions whose resting lines are under a finger, the closest ones alone when some are. */
internal fun MapLibreMap.routesUnder(
    finger: PointF,
    pixelsPerDp: Float,
): List<String> =
    REACHES_DP
        .firstNotNullOfOrNull { dp ->
            val reach = dp * pixelsPerDp
            val box = RectF(finger.x - reach, finger.y - reach, finger.x + reach, finger.y + reach)
            queryRenderedFeatures(box, ROUTES)
                .mapNotNull { it.id() }
                .distinct()
                .ifEmpty { null }
        }.orEmpty()
