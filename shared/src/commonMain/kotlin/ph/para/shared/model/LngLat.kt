package ph.para.shared.model

/** A point on the ground, in degrees. The published files write it `[lng, lat]`. */
public data class LngLat(
    val lng: Double,
    val lat: Double,
)
