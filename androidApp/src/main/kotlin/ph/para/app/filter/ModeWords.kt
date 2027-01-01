package ph.para.app.filter

import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ph.para.app.R
import ph.para.app.design.Icon
import ph.para.app.design.ParaColors
import ph.para.shared.domain.ModePick

private val ICON = 20.dp

@Composable
internal fun modeName(pick: ModePick): String =
    stringResource(
        when (pick) {
            ModePick.Jeep -> R.string.mode_jeepney
            ModePick.EJeep -> R.string.mode_e_jeep
            ModePick.Uv -> R.string.mode_uv_express
            ModePick.Bus -> R.string.mode_bus
            ModePick.P2p -> R.string.mode_p2p
            ModePick.Train -> R.string.mode_train
            ModePick.Ferry -> R.string.mode_ferry
        },
    )

@Composable
internal fun ModeIcon(pick: ModePick) {
    when (pick) {
        ModePick.Jeep -> {
            ModePicture(R.drawable.ic_jeepney)
        }

        ModePick.EJeep -> {
            ModePicture(R.drawable.ic_e_jeep)
        }

        ModePick.Uv -> {
            ModePicture(R.drawable.ic_uv_express)
        }

        ModePick.Bus -> {
            ModePicture(R.drawable.ic_bus)
        }

        // One bus to another: P2P.
        ModePick.P2p -> {
            Row {
                ModePicture(R.drawable.ic_bus)
                Icon(R.drawable.ic_two, ICON, ParaColors.textQuaternary)
                ModePicture(R.drawable.ic_bus)
            }
        }

        ModePick.Train -> {
            ModePicture(R.drawable.ic_train)
        }

        ModePick.Ferry -> {
            ModePicture(R.drawable.ic_ferry)
        }
    }
}

@Composable
private fun ModePicture(icon: Int) = Icon(icon, ICON, ParaColors.textPrimary)
