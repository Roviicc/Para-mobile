package ph.para.shared.model

/** The drawn geometry of one direction: the road it follows, in the order it was drawn. */
public data class Line(
    val points: List<LngLat>,
)
