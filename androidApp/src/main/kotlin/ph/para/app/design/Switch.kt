package ph.para.app.design

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp

private val EDGE = 0.6.dp
private val KNOB = 24.dp
private val KNOB_ON_AT = 26.dp

/** The website's switch. Only drawn: the row it is in takes the tap, and says whether it is on. */
@Composable
internal fun Switch(
    isOn: Boolean,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(ParaRadii.md)
    val edge = if (isOn) ParaColors.brandBorder else ParaColors.paraBorderControl
    val knobAt by animateDpAsState(
        targetValue = if (isOn) KNOB_ON_AT else 0.dp,
        animationSpec = tween(ParaMotion.QUICK_MS, easing = ParaMotion.move),
        label = "knob",
    )
    Box(
        modifier
            .size(width = 50.dp, height = KNOB)
            .background(if (isOn) ParaColors.brandSurface else ParaColors.paraBorderControl, shape)
            .border(EDGE, edge, shape),
    ) {
        Box(
            Modifier
                .offset { IntOffset(knobAt.roundToPx(), 0) }
                .size(KNOB)
                .background(ParaColors.surface, shape)
                .border(EDGE, edge, shape),
        )
    }
}
