package ph.para.shared.model

/**
 * One direction's full line.
 *
 * @property line null for a direction with no line.
 * @property pass null when the file has no stretches, or none that can be read.
 */
public data class LineFile(
    val line: Line?,
    val pass: LinePass?,
)

/**
 * Where a line passes its hintuans, worked out by the publish.
 *
 * @property stretches the pieces of line past each hintuan. Those of [beside] come last, in order.
 * @property key what they were worked out against. Another key means another night's map.
 */
public data class LinePass(
    val stretches: List<List<LngLat>>,
    val key: String,
    val beside: List<BesideStop>,
)

/** A hintuan a line stops at beside it, and where that is, in metres along the file's line. */
public data class BesideStop(
    val hotspotId: String,
    val fromM: Double,
    val toM: Double,
)
