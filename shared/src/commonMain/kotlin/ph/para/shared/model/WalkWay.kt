package ph.para.shared.model

/** A square of the basemap's tiles, by its zoom, its column and its row. */
public data class TileAddress(
    val z: Int,
    val x: Int,
    val y: Int,
)

/**
 * A street, footway or other way of the basemap, as its tiles hold it.
 *
 * @property lines a line's points, a line in parts, or a pedestrian area's rings, walked round
 *   their edge.
 * @property tile the tile it was read from, so that the copy a tile keeps of its neighbour's edge is
 *   cut off. Null where that is not known.
 */
public data class WalkWay(
    val lines: List<List<LngLat>>,
    val facts: WayFacts,
    val tile: TileAddress? = null,
)

/**
 * What the tiles say of a way, in OpenMapTiles' own words (its `transportation` layer).
 *
 * @property layer how many levels over the ground it is, or under it. Null where it says none.
 */
public data class WayFacts(
    val wayClass: String? = null,
    val subclass: String? = null,
    val brunnel: String? = null,
    val layer: Int? = null,
    val access: String? = null,
    val foot: String? = null,
    val isRamp: Boolean = false,
    val isIndoor: Boolean = false,
)
