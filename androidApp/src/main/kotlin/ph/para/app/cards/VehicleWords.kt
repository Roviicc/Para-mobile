package ph.para.app.cards

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import ph.para.app.R
import ph.para.shared.model.Bound
import ph.para.shared.model.Vehicle

@DrawableRes
internal fun iconOf(vehicle: Vehicle): Int =
    when (vehicle) {
        Vehicle.Lrt1, Vehicle.Lrt2, Vehicle.Mrt3 -> R.drawable.ic_train
        Vehicle.Jeepney -> R.drawable.ic_jeepney
        Vehicle.EJeep -> R.drawable.ic_e_jeep
        Vehicle.Bus, Vehicle.EdsaCarousel -> R.drawable.ic_bus
        Vehicle.Ferry -> R.drawable.ic_ferry
        Vehicle.UvExpress -> R.drawable.ic_uv_express
    }

/** A vehicle's name on a card. */
@Composable
internal fun badgeName(vehicle: Vehicle): String =
    stringResource(
        when (vehicle) {
            Vehicle.Lrt1 -> R.string.vehicle_lrt_1
            Vehicle.Lrt2 -> R.string.vehicle_lrt_2
            Vehicle.Mrt3 -> R.string.vehicle_mrt_3
            Vehicle.Jeepney -> R.string.vehicle_jeep
            Vehicle.EJeep -> R.string.mode_e_jeep
            Vehicle.Bus -> R.string.mode_bus
            Vehicle.Ferry -> R.string.mode_ferry
            Vehicle.UvExpress -> R.string.mode_uv_express
            Vehicle.EdsaCarousel -> R.string.vehicle_carousel
        },
    )

@Composable
internal fun boundName(bound: Bound): String =
    stringResource(
        when (bound) {
            Bound.Northbound -> R.string.northbound
            Bound.Southbound -> R.string.southbound
            Bound.Eastbound -> R.string.eastbound
            Bound.Westbound -> R.string.westbound
        },
    )

/** What is ridden, as a trip says it: a train's line in full. */
@Composable
internal fun transportMode(vehicle: Vehicle): String =
    when (vehicle) {
        Vehicle.Lrt1 -> stringResource(R.string.vehicle_lrt_line_1)

        Vehicle.Lrt2 -> stringResource(R.string.vehicle_lrt_line_2)

        Vehicle.Mrt3 -> stringResource(R.string.vehicle_mrt_line_3)

        Vehicle.Jeepney,
        Vehicle.EJeep,
        Vehicle.Bus,
        Vehicle.Ferry,
        Vehicle.UvExpress,
        Vehicle.EdsaCarousel,
        -> badgeName(vehicle)
    }
