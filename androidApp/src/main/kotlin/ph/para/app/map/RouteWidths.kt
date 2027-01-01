package ph.para.app.map

import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.expressions.Expression.exponential
import org.maplibre.android.style.expressions.Expression.interpolate
import org.maplibre.android.style.expressions.Expression.stop
import org.maplibre.android.style.expressions.Expression.zoom
import kotlin.math.pow

/*
 * How wide a route's line is at every zoom, as the website has it (line-style.ts): half the
 * basemap's own road, so that road shows on either side.
 */
private const val GROWTH = 1.3
private const val FAR_ZOOM = 10.0
private const val NEAR_ZOOM = 20.0
private const val FAR_DP = 1.0
private const val NEAR_DP = 10.0

/** At rest a line is a little wider, to be found from far out. */
private const val REST_BOOST = 1.2

/** Lit, it stands proud of the road's half, and far out a little wider too. */
private const val LIT_EXTRA_DP = 3.0
private const val LIT_BOOST = 1.2
private const val BOOST_WHOLE_TO_ZOOM = 16.0
private const val BOOST_GONE_AT_ZOOM = 18.0

/** A lit line's casing shows one dp on either side. */
internal const val CASING_EXTRA_DP = 2.0

/** The half road's width, between its two ends. */
private fun halfRoadDp(zoom: Double): Double {
    val share = (GROWTH.pow(zoom - FAR_ZOOM) - 1) / (GROWTH.pow(NEAR_ZOOM - FAR_ZOOM) - 1)
    return FAR_DP + share * (NEAR_DP - FAR_DP)
}

/** A lit line's width at each zoom its curve turns at. */
internal val litStops: List<Pair<Double, Double>> =
    listOf(
        FAR_ZOOM to (halfRoadDp(FAR_ZOOM) + LIT_EXTRA_DP) * LIT_BOOST,
        BOOST_WHOLE_TO_ZOOM to (halfRoadDp(BOOST_WHOLE_TO_ZOOM) + LIT_EXTRA_DP) * LIT_BOOST,
        BOOST_GONE_AT_ZOOM to halfRoadDp(BOOST_GONE_AT_ZOOM) + LIT_EXTRA_DP,
        NEAR_ZOOM to NEAR_DP + LIT_EXTRA_DP,
    )

internal fun restingWidth(): Expression =
    curve(listOf(FAR_ZOOM to FAR_DP * REST_BOOST, NEAR_ZOOM to NEAR_DP * REST_BOOST))

internal fun litWidth(extraDp: Double = 0.0): Expression =
    curve(litStops.map { (zoom, width) -> zoom to width + extraDp })

/** How much to grow a picture `acrossDp` wide so that it fills a lit line. */
internal fun litPictureSize(acrossDp: Float): Expression =
    curve(litStops.map { (zoom, width) -> zoom to width / acrossDp })

// MapLibre takes the stops no other way, and there are four at most.
@Suppress("SpreadOperator")
private fun curve(stops: List<Pair<Double, Double>>): Expression =
    interpolate(
        exponential(GROWTH),
        zoom(),
        *stops.map { (zoom, width) -> stop(zoom, width) }.toTypedArray(),
    )
