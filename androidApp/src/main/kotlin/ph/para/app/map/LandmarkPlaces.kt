package ph.para.app.map

import androidx.compose.ui.graphics.Color
import com.google.gson.JsonObject
import org.maplibre.android.maps.Style
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point
import ph.para.app.design.ParaColors
import ph.para.shared.model.LandmarkKind
import ph.para.shared.model.MapLandmark

/** Where the basemap's own marker for the place takes over, as the website has it. */
private const val STREETS_FROM_ZOOM = 14
private const val PARKS_FROM_ZOOM = 17

/** A terminal's marker stays: the basemap has none of its own. */
private const val NEVER_ZOOM = 24

private class LandmarkLook(
    val picture: String,
    val name: Color,
    val untilZoom: Int,
)

private fun lookOf(kind: LandmarkKind): LandmarkLook =
    when (kind) {
        LandmarkKind.Airport -> transport(STREETS_FROM_ZOOM)
        LandmarkKind.AirportTerminal -> transport(NEVER_ZOOM)
        LandmarkKind.Mall -> place("shop", ParaColors.mapEstablishmentShoppingContent)
        LandmarkKind.University -> place("college", ParaColors.mapEstablishmentEducationContent)
        LandmarkKind.Hospital -> place("hospital", ParaColors.mapEstablishmentHealthContent)
        LandmarkKind.Park -> place("park", ParaColors.mapEstablishmentParkContent, PARKS_FROM_ZOOM)
    }

private fun transport(untilZoom: Int) =
    place("airport", ParaColors.mapEstablishmentTransportContent, untilZoom)

private fun place(
    glyph: String,
    name: Color,
    untilZoom: Int = STREETS_FROM_ZOOM,
) = LandmarkLook("establishment-$glyph", name, untilZoom)

/** Names the landmarks on the layer the website's style has for them. */
internal fun Style.showLandmarks(landmarks: List<MapLandmark>) {
    getSourceAs<GeoJsonSource>(LANDMARKS)?.setGeoJson(landmarkFeatures(landmarks))
}

/** Each place with the facts that layer reads, by the names it reads them by. */
internal fun landmarkFeatures(landmarks: List<MapLandmark>): FeatureCollection =
    FeatureCollection.fromFeatures(
        landmarks.map { landmark ->
            val look = lookOf(landmark.kind)
            val facts = JsonObject()
            facts.addProperty("name", landmark.name)
            facts.addProperty("areaHa", landmark.areaHa)
            facts.addProperty("fromZoom", landmark.fromZoom)
            facts.addProperty("untilZoom", look.untilZoom)
            facts.addProperty("image", look.picture)
            facts.addProperty("nameColour", look.name.toCss())
            Feature.fromGeometry(Point.fromLngLat(landmark.at.lng, landmark.at.lat), facts)
        },
    )
