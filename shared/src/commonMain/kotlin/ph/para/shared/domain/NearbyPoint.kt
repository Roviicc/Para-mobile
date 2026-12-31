package ph.para.shared.domain

import ph.para.shared.model.LngLat

/** Whose point the routes near are measured from. */
public enum class NearbyFrom {
    Commuter,

    /** The middle of the map in sight, once the commuter has moved the map. */
    Middle,
}

/** The point the routes near are measured from, and whose it is. Nothing is offered with neither. */
public data class NearbyPoint(
    val from: NearbyFrom?,
    val at: LngLat?,
) {
    /** Without the point, which may be the commuter's, so that no log or crash report carries it. */
    override fun toString(): String = "NearbyPoint(from=$from)"
}

/** How far the point moves before the routes are worked out again: a fix's jitter is no move. */
private const val MOVED_M = 50

/**
 * The commuter's place while the camera is on them. Once they have moved the map off it, the middle
 * of the map in sight, location on or off. Nothing with location off and the map never moved.
 *
 * @param hasFix location is on, and a fix has come.
 * @param isOnCommuter the camera follows the commuter.
 */
public fun nearbyFrom(
    hasFix: Boolean,
    isOnCommuter: Boolean,
    hasMovedMap: Boolean,
): NearbyFrom? =
    when {
        hasFix && isOnCommuter -> NearbyFrom.Commuter
        hasMovedMap -> NearbyFrom.Middle
        hasFix -> NearbyFrom.Commuter
        else -> null
    }

/**
 * Whether the map still counts as moved off the commuter: until the camera next comes onto them.
 * Only their hand moves it off. The app's own camera, framing a walk, changes nothing.
 */
public fun hasMovedMapNow(
    wasOnCommuter: Boolean,
    isOnCommuter: Boolean,
    hasMovedMap: Boolean,
): Boolean = hasMovedMap && (wasOnCommuter || !isOnCommuter)

/**
 * The point itself. The middle counts only once the map has come to rest (`middleAt`). Until then
 * the commuter's place holds, so the list does not change under the finger.
 */
public fun nearbyPoint(
    live: NearbyFrom?,
    commuterAt: LngLat?,
    middleAt: LngLat?,
): NearbyPoint {
    val isBeforeRest = live == NearbyFrom.Middle && middleAt == null
    val from = if (isBeforeRest && commuterAt != null) NearbyFrom.Commuter else live
    val at =
        when (from) {
            NearbyFrom.Commuter -> commuterAt
            NearbyFrom.Middle -> middleAt
            null -> null
        }
    return NearbyPoint(from, at)
}

/** Whether the point moved far enough to work the routes out again. Location going on or off did. */
public fun hasMovedEnough(
    from: LngLat?,
    to: LngLat?,
): Boolean = if (from != null && to != null) haversine(from, to) >= MOVED_M else from != to
