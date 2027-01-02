package ph.para.shared.domain

import ph.para.shared.model.WayFacts

/*
 * Which of the basemap's ways a walker may use, and what each costs them, as the website has it
 * (walk-ways.ts). One-way streets are ignored: they bind cars, not people on foot.
 */

/**
 * How a walkable way is walked.
 *
 * @property level ways meet only where their levels agree.
 * @property costFactor its cost for each metre walked. 1 is a plain street's, and a little more
 *   steps' or a flyover's.
 */
internal data class WalkKind(
    val level: WalkLevel,
    val costFactor: Double,
)

internal data class WalkLevel(
    val kind: Kind,
    val layer: Int,
) {
    enum class Kind { Ground, Bridge, Tunnel }

    /** At street level, where a way's end may join others anywhere. */
    val isGround: Boolean
        get() = kind == Kind.Ground
}

/**
 * Car roads a walker may use. A motorway (the Skyway, NLEX) is never walked, nor is a trunk road:
 * EDSA's main lanes, but also Roxas Boulevard and Bonifacio Drive, which the tiles can't tell
 * apart. A footbridge over them is a footway, and is walked.
 */
private val roadClasses = setOf("primary", "secondary", "tertiary", "minor", "service", "track")

/** Every class of way a walker may use, for the rest to be left where they are. */
public val walkedClasses: Set<String>
    get() = roadClasses + PATH + PIER

/** Platforms and indoor corridors join no street in the tiles, so they are left out. */
private val pathSubclasses =
    setOf("footway", "steps", "pedestrian", "path", "cycleway", "bridleway")

/** What opens to walkers a way that is closed to the rest. */
private val footAllowed = setOf("yes", "designated", "permissive")
private val footForbidden = setOf("no", "private")

private const val PATH = "path"
private const val PIER = "pier"
private const val BRIDGE = "bridge"
private const val TUNNEL = "tunnel"

private const val STEPS_FACTOR = 1.3

/** A road bridge may be a flyover, so the street under it wins a near tie. */
private const val ROAD_BRIDGE_FACTOR = 1.2

/** A road whose footway is mapped beside it: that footway wins a tie. */
private const val SIDEPATH_FACTOR = 1.05

/**
 * A way closed to the public (a campus's or a gated village's road) is walked only when nothing
 * else will do. It is how a walk that starts inside a campus gets out, and none cuts through one.
 */
private const val CLOSED_FACTOR = 3.0

private fun isWalkable(way: WayFacts): Boolean =
    when {
        way.foot in footForbidden || way.isIndoor || way.isRamp -> false

        way.wayClass == PIER -> true

        way.wayClass == PATH -> (way.subclass ?: PATH) in pathSubclasses

        // A car underpass (Quiapo's, Lawton's) has no footway. A pedestrian one is a path.
        else -> way.wayClass in roadClasses && way.brunnel != TUNNEL
    }

private fun costFactorOf(way: WayFacts): Double {
    val isRoad = way.wayClass != PATH && way.wayClass != PIER
    val open =
        when {
            way.subclass == "steps" -> STEPS_FACTOR
            isRoad && way.brunnel == BRIDGE -> ROAD_BRIDGE_FACTOR
            way.foot == "use_sidepath" -> SIDEPATH_FACTOR
            else -> 1.0
        }
    val isClosed = way.access == "no" && way.foot !in footAllowed
    return if (isClosed) open * CLOSED_FACTOR else open
}

private fun levelOf(way: WayFacts): WalkLevel =
    when (way.brunnel) {
        BRIDGE -> WalkLevel(WalkLevel.Kind.Bridge, way.layer ?: 1)
        TUNNEL -> WalkLevel(WalkLevel.Kind.Tunnel, way.layer ?: -1)
        else -> WalkLevel(WalkLevel.Kind.Ground, way.layer ?: 0)
    }

/** How a way is walked, or null when a walker may not use it. */
internal fun walkKind(way: WayFacts): WalkKind? =
    if (isWalkable(way)) WalkKind(levelOf(way), costFactorOf(way)) else null
