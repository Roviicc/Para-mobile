package ph.para.shared.domain

import ph.para.shared.model.Direction
import ph.para.shared.model.TransportMode
import ph.para.shared.model.Vehicle

/** One kind of ride the route list's filter can pick, in the order it lists them. */
public enum class ModePick { Jeep, EJeep, Uv, Bus, P2p, Train, Ferry }

/**
 * Whether a direction stays listed under these picks. None picked lists every route, and so does
 * every one picked.
 */
public fun passesModePicks(
    direction: Direction,
    picks: Set<ModePick>,
): Boolean {
    val isNarrowed = picks.isNotEmpty() && picks.size < ModePick.entries.size
    return !isNarrowed || picks.any { isRideOf(direction, it) }
}

/** By vehicle, not by colour: a tricycle wears the jeepney's, but is none. */
private fun isRideOf(
    direction: Direction,
    pick: ModePick,
): Boolean {
    val vehicle = vehicleOf(direction)
    return when (pick) {
        ModePick.Jeep -> {
            vehicle == Vehicle.Jeepney
        }

        ModePick.EJeep -> {
            vehicle == Vehicle.EJeep
        }

        ModePick.Uv -> {
            vehicle == Vehicle.UvExpress
        }

        ModePick.Bus -> {
            vehicle == Vehicle.Bus
        }

        ModePick.P2p -> {
            direction.route.mode == TransportMode.P2p || vehicle == Vehicle.EdsaCarousel
        }

        ModePick.Train -> {
            vehicle == Vehicle.Lrt1 || vehicle == Vehicle.Lrt2 || vehicle == Vehicle.Mrt3
        }

        ModePick.Ferry -> {
            vehicle == Vehicle.Ferry
        }
    }
}
