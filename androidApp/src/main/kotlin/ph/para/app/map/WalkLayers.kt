package ph.para.app.map

import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point
import ph.para.app.design.ParaColors
import ph.para.app.walk.DrawnWalk

/*
 * The walk to a route near, as the website draws it (walk-layers.ts, walk-foot.ts): dashed, with a
 * foot along it every so often, and a ring where the route is boarded.
 */

private const val WALK = "para-walk"
private const val FEET = "para-walk-feet"
private const val FOOT = "para-walk-foot"
private const val BOARD = "para-walk-board"

/** A dash and the gap after it, in widths of the line, before its round ends. */
private val dashes = arrayOf(0.5f, 2f)
private const val FEET_APART_DP = 80f

/** A foot's picture has its toes up, and a line starts to the right. */
private const val FOOT_DEGREES = 90f
private const val RING_DP = 7f
private const val RING_EDGE_DP = 4f

/** Where no walk along the streets was found. */
private const val STRAIGHT_OPACITY = 0.45f

/** Adds the walk's line and its feet under the lit routes, so that the line it meets is over its end. */
internal fun Style.addWalkLayers() {
    addImage(FOOT, footPicture())
    addSource(GeoJsonSource(WALK))
    addLayerBelow(
        LineLayer(WALK, WALK).withProperties(
            PropertyFactory.lineColor(paint(ParaColors.mapTrailLakad)),
            PropertyFactory.lineWidth(litWidth()),
            PropertyFactory.lineDasharray(dashes),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
        ),
        LIT_CASING,
    )
    addLayerBelow(
        SymbolLayer(FEET, WALK).withProperties(
            PropertyFactory.symbolPlacement(Property.SYMBOL_PLACEMENT_LINE),
            PropertyFactory.symbolSpacing(FEET_APART_DP),
            PropertyFactory.iconImage(FOOT),
            PropertyFactory.iconRotate(FOOT_DEGREES),
            PropertyFactory.iconRotationAlignment(Property.ICON_ROTATION_ALIGNMENT_MAP),
            PropertyFactory.iconKeepUpright(false),
            PropertyFactory.iconAllowOverlap(true),
            PropertyFactory.iconIgnorePlacement(true),
        ),
        LIT_CASING,
    )
}

/** Adds the ring where the route is boarded, over every line and name there is by then. */
internal fun Style.addWalksEnd() {
    addSource(GeoJsonSource(BOARD))
    addLayer(
        CircleLayer(BOARD, BOARD).withProperties(
            PropertyFactory.circleRadius(RING_DP),
            PropertyFactory.circleColor(paint(ParaColors.textOnFill)),
            PropertyFactory.circleStrokeWidth(RING_EDGE_DP),
            PropertyFactory.circleStrokeColor(paint(ParaColors.mapTrailLakad)),
        ),
    )
}

/** Draws this walk, or none. */
internal fun Style.showWalk(walk: DrawnWalk?) {
    // Another style may be on its way, and this one's layers are gone by then.
    if (!isFullyLoaded) return
    val opacity = if (walk?.isStraight == true) STRAIGHT_OPACITY else 1f
    getLayer(WALK)?.setProperties(PropertyFactory.lineOpacity(opacity))
    getLayer(FEET)?.setProperties(PropertyFactory.iconOpacity(opacity))
    val line = walk?.let { Feature.fromGeometry(it.line.toLineString()) }
    val end = walk?.ends?.end?.let { Feature.fromGeometry(Point.fromLngLat(it.lng, it.lat)) }
    getSourceAs<GeoJsonSource>(WALK)
        ?.setGeoJson(FeatureCollection.fromFeatures(listOfNotNull(line)))
    getSourceAs<GeoJsonSource>(BOARD)
        ?.setGeoJson(FeatureCollection.fromFeatures(listOfNotNull(end)))
}
