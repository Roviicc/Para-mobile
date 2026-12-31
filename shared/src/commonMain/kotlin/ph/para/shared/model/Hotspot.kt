package ph.para.shared.model

/** Where a route's jeeps are based, or where people wait and board along the way. */
public enum class HotspotKind { Terminal, Hintuan }

/** A way of travel, as riders and the train operators say it. */
public enum class Bound { Northbound, Southbound, Eastbound, Westbound }

/**
 * A station's entrance.
 *
 * @property bound the bound it leads to, or null when it leads to both.
 */
public data class EntryPoint(
    val bound: Bound?,
    val at: LngLat,
)

/**
 * One drawn box on the ground where jeeps wait, or people board.
 *
 * @property name what is written on the ground, "SM Fairview Terminal B".
 * @property informal what people say, "SM Fairview". Boxes that share it are one place.
 * @property aliases other ways people say the same place, for a search.
 * @property area its box: the corners of each ring, the last closing on the first.
 * @property line the train, ferry or Carousel line it is a station of.
 * @property bound the one way of travel it serves, or null when it serves every way.
 * @property entryPoints a station's entrances, or null when none are marked.
 * @property directionIds the directions that stop here, known only for a box with a [bound].
 */
public data class Hotspot(
    val id: String,
    val name: String,
    val informal: String?,
    val aliases: List<String>,
    val kind: HotspotKind,
    val point: LngLat,
    val area: List<List<LngLat>>?,
    val note: String?,
    val createdAt: String,
    val line: String? = null,
    val bound: Bound? = null,
    val entryPoints: List<EntryPoint>? = null,
    val directionIds: Set<String>? = null,
)

/**
 * A direction stops at a hotspot.
 *
 * @property sequence orders a direction's links, and means nothing else.
 */
public data class HotspotLink(
    val directionId: String,
    val hotspotId: String,
    val sequence: Double,
)
