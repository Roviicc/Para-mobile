package ph.para.app.sheet

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import ph.para.app.design.ParaMotion
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

private val rises = tween<Float>(ParaMotion.GENTLE_MS, easing = ParaMotion.enter)
private val sinks = tween<Float>(ParaMotion.GENTLE_MS, easing = ParaMotion.exit)
private val settles = tween<Float>(ParaMotion.SHEET_MS, easing = ParaMotion.enter)

/**
 * How far a sheet over everything else has risen from under the screen. A finger can pull it down
 * again, and off.
 */
@Stable
internal class Rise(
    isOpen: Boolean,
) {
    private var risen by mutableFloatStateOf(if (isOpen) 1f else 0f)
    private var move: Job? = null
    private var travelDp = 0f

    /** How a sheet that a finger pulled off goes on, from where the finger left it. */
    private var pulledOff: AnimationSpec<Float>? = null

    /** Until it has sunk all the way. */
    var isInSight by mutableStateOf(isOpen)
        private set

    /** On its way down, when nothing on it can be used any more. */
    var isLeaving by mutableStateOf(false)
        private set

    /** The highest it stood since a finger took it. Null while none has. */
    private var takenAt: Float? = null

    /** A finger has pulled it down, and not all the way back up. */
    val isPulled: Boolean
        get() = takenAt != null && risen < 1f

    fun share(): Float = risen

    suspend fun goTo(isOpen: Boolean) {
        isLeaving = !isOpen
        val goesOn = pulledOff
        pulledOff = null
        if (isOpen) {
            isInSight = true
            moveTo(1f, rises)
        } else {
            moveTo(0f, goesOn ?: sinks)
            isInSight = false
        }
    }

    /** Told how far it goes from standing to out of sight, which is more than its height on a wide screen. */
    fun measure(travelDp: Float) {
        this.travelDp = travelDp
    }

    /**
     * Follows a finger down, and back up as far as it stood.
     *
     * @return how much of it was used.
     */
    fun pullBy(downDp: Float): Float {
        if (isLeaving || travelDp <= 0) return 0f
        move?.cancel()
        val from = risen
        // One taken as it still rises has not been pulled from the top.
        takenAt = maxOf(takenAt ?: from, from)
        risen = (from - downDp / travelDp).coerceIn(0f, 1f)
        return (from - risen) * travelDp
    }

    /**
     * A finger lets it go. Where it would coast to says whether it closes: past half its height it
     * does, and else it goes back up.
     *
     * @param velocity upwards, in dp a millisecond.
     * @return whether it is to be closed.
     */
    suspend fun letGo(
        velocity: Float,
        heightDp: Float,
    ): Boolean {
        if (isLeaving) return false
        val pulledDp = ((takenAt ?: risen) - risen) * travelDp
        if (pulledDp - velocity * COAST_REACH_MS > heightDp / 2) {
            pulledOff = onwards(risen * travelDp, velocity)
            return true
        }
        moveTo(1f, settles)
        return false
    }

    /** Ends where it is when a finger takes it. */
    private suspend fun moveTo(
        share: Float,
        spec: AnimationSpec<Float>,
    ) = coroutineScope {
        takenAt = null
        move?.cancel()
        move =
            launch(start = CoroutineStart.UNDISPATCHED) {
                animate(risen, share, animationSpec = spec) { value, _ -> risen = value }
            }
    }
}

/** The rest of the way down: at the finger's speed when it was thrown, as a sheet coasts. */
private fun onwards(
    leftDp: Float,
    velocity: Float,
): AnimationSpec<Float> {
    if (velocity >= 0) return settles
    val ms = min(ParaMotion.SHEET_MS.toFloat(), COAST_STARTS_AT * leftDp / abs(velocity))
    return tween(ms.roundToInt(), easing = CoastEasing)
}

/** As the website's Map Data Source sheet comes and goes, from wherever it is when it turns back. */
@Composable
internal fun rememberRise(isOpen: Boolean): Rise {
    val rise = remember { Rise(isOpen) }
    LaunchedEffect(isOpen) { rise.goTo(isOpen) }
    return rise
}
