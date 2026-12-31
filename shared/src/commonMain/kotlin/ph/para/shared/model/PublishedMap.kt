package ph.para.shared.model

/**
 * The published index: every route, hotspot and link.
 *
 * @property publishedAt when this content was published, ISO 8601, UTC.
 * @property attribution the credit to show wherever the data is.
 * @property skipped how many rows this build could not read, and left out.
 */
public data class PublishedMap(
    val publishedAt: String,
    val license: String?,
    val attribution: String?,
    val directions: List<Direction>,
    val hotspots: List<Hotspot>,
    val links: List<HotspotLink>,
    val skipped: Int,
)
