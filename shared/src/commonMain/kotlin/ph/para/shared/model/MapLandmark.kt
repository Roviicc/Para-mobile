package ph.para.shared.model

/** What a landmark on the map is. */
public enum class LandmarkKind { Airport, AirportTerminal, Mall, University, Hospital, Park }

/**
 * A big place from OpenStreetMap, which the map names before its streets show.
 *
 * @property fromZoom the zoom it first shows at, by its size.
 * @property areaHa its size in hectares. The bigger of two in each other's way is shown.
 */
public data class MapLandmark(
    val kind: LandmarkKind,
    val at: LngLat,
    val fromZoom: Double,
    val areaHa: Double,
    val name: String,
)
