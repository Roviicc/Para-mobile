package ph.para.app.map

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.google.gson.JsonObject
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.expressions.Expression.color
import org.maplibre.android.style.expressions.Expression.get
import org.maplibre.android.style.expressions.Expression.match
import org.maplibre.android.style.expressions.Expression.stop
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point
import ph.para.app.design.ParaColors
import ph.para.shared.model.RailLine

internal const val ROUTES = "para-routes"
internal const val LIT = "para-lit"
internal const val LIT_CASING = "para-lit-casing"
private const val PASS = "para-pass"
private const val CHEVRONS = "para-chevrons"
private const val CHEVRON_LIGHT = "para-chevron-light"
private const val CHEVRON_DARK = "para-chevron-dark"

private const val COLOR = "color"
private const val ARROW = "arrow"
private const val DEGREES = "degrees"

/** The green stretches show from here in, where a hintuan can be told from the road. */
private const val PASS_FROM_ZOOM = 15f

/** The picture points right, and a bearing starts from up. */
private const val PICTURE_DEGREES = 90.0

/** Adds the routes' layers to a style, with no route on them yet. */
internal fun Style.addRouteLayers() {
    addImage(CHEVRON_LIGHT, chevron(ParaColors.mapRouteLineArrowRest))
    addImage(CHEVRON_DARK, chevron(ParaColors.mapRouteLineArrowInverse))
    listOf(ROUTES, LIT, PASS, CHEVRONS).forEach { addSource(GeoJsonSource(it)) }
    addUnderNames(lineLayer(ROUTES, ROUTES, restingColor(), restingWidth()))
    addUnderNames(
        lineLayer(LIT_CASING, LIT, paint(ParaColors.mapRouteLineCasing), litWidth(CASING_EXTRA_DP)),
    )
    addUnderNames(lineLayer(LIT, LIT, get(COLOR), litWidth()))
    addUnderNames(
        lineLayer(PASS, PASS, paint(ParaColors.mapRouteLineHintuanSurfaceDefault), litWidth())
            .withProperties(PropertyFactory.lineCap(Property.LINE_CAP_BUTT))
            .apply { minZoom = PASS_FROM_ZOOM },
    )
    addUnderNames(chevronLayer())
}

/** The routes at rest. */
internal fun Style.showRoutes(routes: FeatureCollection) {
    getSourceAs<GeoJsonSource>(ROUTES)?.setGeoJson(routes)
}

/** Draws these over the rest, or none. */
internal fun Style.showLit(lit: List<LitRoute>) {
    getSourceAs<GeoJsonSource>(LIT)?.setGeoJson(
        FeatureCollection.fromFeatures(
            lit.map { route ->
                val look = JsonObject()
                look.addProperty(COLOR, route.look.line.toCss())
                Feature.fromGeometry(route.line.toLineString(), look)
            },
        ),
    )
    getSourceAs<GeoJsonSource>(PASS)?.setGeoJson(
        FeatureCollection.fromFeatures(
            lit.flatMap { it.pass }.map { Feature.fromGeometry(it.toLineString()) },
        ),
    )
}

private fun lineLayer(
    id: String,
    source: String,
    color: Expression,
    width: Expression,
): LineLayer =
    LineLayer(id, source).withProperties(
        PropertyFactory.lineColor(color),
        PropertyFactory.lineWidth(width),
        PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
        PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
    )

/** Each train line's own pale, and the brand's for every other route. */
private fun restingColor(): Expression =
    match(
        get(LINE),
        paint(ParaColors.mapRouteLineSurfaceDefault),
        stop(
            RailLine.Lrt1.code,
            paint(ParaColors.mapRailLightRailWayOneSurfacePale),
        ),
        stop(
            RailLine.Lrt2.code,
            paint(ParaColors.mapRailLightRailWayTwoSurfacePale),
        ),
        stop(
            RailLine.Mrt3.code,
            paint(ParaColors.mapRailMetroRailWayThreeSurfacePale),
        ),
    )

/** Which way a lit line runs. */
private fun chevronLayer(): SymbolLayer =
    SymbolLayer(CHEVRONS, CHEVRONS).withProperties(
        PropertyFactory.iconImage(get(ARROW)),
        PropertyFactory.iconSize(litPictureSize(CHEVRON_ACROSS_DP)),
        PropertyFactory.iconRotate(get(DEGREES)),
        PropertyFactory.iconRotationAlignment(Property.ICON_ROTATION_ALIGNMENT_MAP),
        PropertyFactory.iconAllowOverlap(true),
        PropertyFactory.iconIgnorePlacement(true),
    )

/** Puts the chevrons of the lit lines here, in place of where they were. */
internal fun Style.showChevrons(chevrons: List<Pair<LineLook, PlacedChevron>>) {
    // Another style may be on its way, and this one's sources are gone by then.
    if (!isFullyLoaded) return
    val features =
        chevrons.map { (look, chevron) ->
            val facts = JsonObject()
            facts.addProperty(ARROW, chevronFor(look.arrow))
            facts.addProperty(DEGREES, chevron.degrees - PICTURE_DEGREES)
            Feature.fromGeometry(Point.fromLngLat(chevron.at.lng, chevron.at.lat), facts)
        }
    getSourceAs<GeoJsonSource>(CHEVRONS)?.setGeoJson(FeatureCollection.fromFeatures(features))
}

private fun chevronFor(arrow: Color): String =
    if (arrow == ParaColors.mapRouteLineArrowInverse) CHEVRON_DARK else CHEVRON_LIGHT

internal fun paint(color: Color): Expression = color(color.toArgb())
