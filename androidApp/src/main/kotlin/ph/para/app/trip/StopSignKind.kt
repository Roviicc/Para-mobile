package ph.para.app.trip

import androidx.compose.ui.graphics.Color
import ph.para.app.R
import ph.para.app.design.ParaColors

/** Where a trip starts and ends. Each has its own letter and word, so its colour is never alone. */
internal enum class StopSignKind(
    val fill: Color,
    val ink: Color,
    val icon: Int,
    val word: Int,
) {
    Start(
        fill = ParaColors.directionStartSurface,
        ink = ParaColors.directionStartFill,
        icon = R.drawable.ic_start,
        word = R.string.trip_start,
    ),
    End(
        fill = ParaColors.directionEndSurface,
        ink = ParaColors.directionEndFill,
        icon = R.drawable.ic_end,
        word = R.string.trip_end,
    ),
    Loop(
        fill = ParaColors.bgSurfaceSecondary,
        ink = ParaColors.textPrimary,
        icon = R.drawable.ic_ikot,
        word = R.string.trip_loop,
    ),
}
