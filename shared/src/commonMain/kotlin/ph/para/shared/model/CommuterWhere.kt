package ph.para.shared.model

/** Where the commuter is, and how sure the phone is of it, in metres. It never leaves the phone. */
public data class CommuterWhere(
    val at: LngLat,
    val accuracyM: Double,
)
