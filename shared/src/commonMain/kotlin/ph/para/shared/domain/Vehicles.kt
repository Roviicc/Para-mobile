package ph.para.shared.domain

import ph.para.shared.model.Direction
import ph.para.shared.model.Livery
import ph.para.shared.model.RailLine
import ph.para.shared.model.TransportMode
import ph.para.shared.model.Vehicle

private fun vehicleOf(line: RailLine): Vehicle =
    when (line) {
        RailLine.Lrt1 -> Vehicle.Lrt1
        RailLine.Lrt2 -> Vehicle.Lrt2
        RailLine.Mrt3 -> Vehicle.Mrt3
    }

/** A direction's train line, the ferry or the EDSA Carousel. Null for a road vehicle's. */
public fun railwayOf(direction: Direction): Vehicle? {
    val mode = direction.route.mode
    if (mode == TransportMode.Busway) return Vehicle.EdsaCarousel
    return railLineOf(direction)?.let(::vehicleOf)
        ?: Vehicle.Ferry.takeIf { mode == TransportMode.Ferry }
}

/** A direction's vehicle. Null for a mode the design draws none for: P2P and the tricycle. */
public fun vehicleOf(direction: Direction): Vehicle? {
    railLineOf(direction)?.let { return vehicleOf(it) }
    return when (direction.route.mode) {
        TransportMode.Jeepney -> Vehicle.Jeepney

        TransportMode.EJeepney -> Vehicle.EJeep

        TransportMode.Bus -> Vehicle.Bus

        TransportMode.Ferry -> Vehicle.Ferry

        TransportMode.UvExpress -> Vehicle.UvExpress

        TransportMode.Busway -> Vehicle.EdsaCarousel

        // A train whose line is not named is no line's.
        TransportMode.Lrt, TransportMode.Mrt, TransportMode.P2p, TransportMode.Tricycle -> null
    }
}

/**
 * The colours a direction's card, trip and line wear. P2P borrows UV Express's until it has its
 * own. The tricycle has none yet, and wears the jeepney's.
 */
public fun liveryOf(direction: Direction): Livery =
    when (railwayOf(direction)) {
        Vehicle.Lrt1 -> {
            Livery.LightRailWayOne
        }

        Vehicle.Lrt2 -> {
            Livery.LightRailWayTwo
        }

        Vehicle.Mrt3 -> {
            Livery.MetroRailWayThree
        }

        Vehicle.Ferry -> {
            Livery.Ferry
        }

        Vehicle.EdsaCarousel -> {
            Livery.EdsaCarousel
        }

        Vehicle.Jeepney, Vehicle.EJeep, Vehicle.Bus, Vehicle.UvExpress, null -> {
            roadLiveryOf(direction.route.mode)
        }
    }

private fun roadLiveryOf(mode: TransportMode): Livery =
    when (mode) {
        TransportMode.EJeepney -> Livery.EJeep

        TransportMode.Bus -> Livery.Bus

        TransportMode.UvExpress, TransportMode.P2p -> Livery.UvExpress

        TransportMode.Jeepney,
        TransportMode.Tricycle,
        TransportMode.Lrt,
        TransportMode.Mrt,
        TransportMode.Ferry,
        TransportMode.Busway,
        -> Livery.Jeep
    }
