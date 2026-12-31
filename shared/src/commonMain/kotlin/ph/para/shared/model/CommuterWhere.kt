package ph.para.shared.model

/** Where the commuter is, and how sure the phone is of it, in metres. It never leaves the phone. */
public data class CommuterWhere(
    val at: LngLat,
    val accuracyM: Double,
) {
    /** Without the point, so that no log or crash report can carry it. */
    override fun toString(): String = "CommuterWhere(accuracyM=$accuracyM)"
}
