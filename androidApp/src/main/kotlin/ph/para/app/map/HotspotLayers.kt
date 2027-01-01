package ph.para.app.map

import com.google.gson.JsonObject
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.expressions.Expression.eq
import org.maplibre.android.style.expressions.Expression.get
import org.maplibre.android.style.expressions.Expression.literal
import org.maplibre.android.style.expressions.Expression.match
import org.maplibre.android.style.expressions.Expression.stop
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point
import org.maplibre.geojson.Polygon
import ph.para.app.design.ParaColors
import ph.para.shared.domain.hotspotMapLabels
import ph.para.shared.model.Hotspot
import ph.para.shared.model.HotspotKind

private const val BOXES = "para-hotspots"
private const val BOX_EDGES = "para-hotspot-edges"
private const val NAMES = "para-hotspot-names"

private const val KIND = "kind"
private const val NAME = "name"

/** Boxes and names show once 500 m is no wider than the website's scale bar. */
private const val SHOWN_FROM_ZOOM = 13.8869f

private const val TERMINAL_OPACITY = 0.25f
private const val HINTUAN_OPACITY = 0.3f
private const val EDGE_DP = 0.6f
private const val NAME_SP = 13f
private const val NAME_MAX_EMS = 8f
private const val HALO_DP = 1f

/** The website's own faces, as Para's tiles server names them. */
internal val MAP_FONTS = arrayOf("Livvic Medium", "Noto Sans Regular")

/** Adds the hotspots' boxes under the routes, and their names over everything, with none yet. */
internal fun Style.addHotspotLayers() {
    addSource(GeoJsonSource(BOXES))
    addSource(GeoJsonSource(NAMES))
    addUnderNames(
        FillLayer(BOXES, BOXES)
            .withProperties(
                PropertyFactory.fillColor(
                    byKind(
                        paint(ParaColors.mapOverlayCardTerminalSurface),
                        paint(ParaColors.mapOverlayCardHintuanSurface),
                    ),
                ),
                PropertyFactory.fillOpacity(
                    byKind(literal(TERMINAL_OPACITY), literal(HINTUAN_OPACITY)),
                ),
            ).apply { minZoom = SHOWN_FROM_ZOOM },
    )
    addUnderNames(
        LineLayer(BOX_EDGES, BOXES)
            .withProperties(
                PropertyFactory.lineColor(contentColor()),
                PropertyFactory.lineWidth(EDGE_DP),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
            ).apply { minZoom = SHOWN_FROM_ZOOM },
    )
}

/** The names, the terminals' last, so that where two are in each other's way a terminal's stays. */
internal fun Style.addHotspotNames() {
    listOf(HotspotKind.Hintuan, HotspotKind.Terminal).forEach { kind ->
        addLayer(
            SymbolLayer("$NAMES-${kind.name}", NAMES)
                .withFilter(eq(get(KIND), kind.name))
                .withProperties(
                    PropertyFactory.textField(get(NAME)),
                    PropertyFactory.textFont(MAP_FONTS),
                    PropertyFactory.textSize(NAME_SP),
                    PropertyFactory.textMaxWidth(NAME_MAX_EMS),
                    PropertyFactory.textColor(contentColor()),
                    PropertyFactory.textHaloColor(paint(ParaColors.borderPlain)),
                    PropertyFactory.textHaloWidth(HALO_DP),
                ).apply { minZoom = SHOWN_FROM_ZOOM },
        )
    }
}

internal fun Style.showHotspots(
    boxes: FeatureCollection,
    names: FeatureCollection,
) {
    getSourceAs<GeoJsonSource>(BOXES)?.setGeoJson(boxes)
    getSourceAs<GeoJsonSource>(NAMES)?.setGeoJson(names)
}

internal fun hotspotBoxes(hotspots: List<Hotspot>): FeatureCollection =
    FeatureCollection.fromFeatures(
        hotspots.mapNotNull { hotspot ->
            val rings = hotspot.area ?: return@mapNotNull null
            val corners = rings.map { ring -> ring.map { Point.fromLngLat(it.lng, it.lat) } }
            Feature.fromGeometry(Polygon.fromLngLats(corners), facts(hotspot.kind), hotspot.id)
        },
    )

internal fun hotspotNames(hotspots: List<Hotspot>): FeatureCollection =
    FeatureCollection.fromFeatures(
        hotspotMapLabels(hotspots).map { label ->
            val facts = facts(label.kind).apply { addProperty(NAME, label.name) }
            Feature.fromGeometry(Point.fromLngLat(label.at.lng, label.at.lat), facts)
        },
    )

private fun facts(kind: HotspotKind) = JsonObject().apply { addProperty(KIND, kind.name) }

private fun contentColor(): Expression =
    byKind(
        paint(ParaColors.mapOverlayCardTerminalContent),
        paint(ParaColors.mapOverlayCardHintuanContent),
    )

private fun byKind(
    terminal: Expression,
    hintuan: Expression,
): Expression = match(get(KIND), hintuan, stop(HotspotKind.Terminal.name, terminal))
