package ph.para.app.sheet

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import ph.para.app.design.ParaMotion

/** How far a sheet over everything else has risen from under the screen. */
@Stable
internal class Rise(
    isOpen: Boolean,
) {
    private val risen = Animatable(if (isOpen) 1f else 0f)

    /** Until it has sunk all the way. */
    var isInSight by mutableStateOf(isOpen)
        private set

    /** On its way down, when nothing on it can be used any more. */
    var isLeaving by mutableStateOf(false)
        private set

    fun share(): Float = risen.value

    suspend fun goTo(isOpen: Boolean) {
        isLeaving = !isOpen
        if (isOpen) {
            isInSight = true
            risen.animateTo(1f, tween(ParaMotion.GENTLE_MS, easing = ParaMotion.enter))
        } else {
            risen.animateTo(0f, tween(ParaMotion.GENTLE_MS, easing = ParaMotion.exit))
            isInSight = false
        }
    }
}

/** As the website's Map Data Source sheet comes and goes, from wherever it is when it turns back. */
@Composable
internal fun rememberRise(isOpen: Boolean): Rise {
    val rise = remember { Rise(isOpen) }
    LaunchedEffect(isOpen) { rise.goTo(isOpen) }
    return rise
}
