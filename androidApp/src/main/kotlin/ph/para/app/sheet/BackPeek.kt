package ph.para.app.sheet

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.MutatorMutex
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import ph.para.app.design.LocalIsStill
import ph.para.app.design.ParaMotion

/** Android's own curve for it: most of the peek comes early in the swipe. */
private val PeekEasing = CubicBezierEasing(0.1f, 0.1f, 0f, 1f)

/** How much smaller what closes is at the end of the swipe, by Android's guide. */
private const val PEEK_SHRINKS_BY = 0.1f

/** How far a back swipe has come, for what it would close to shrink with it. */
@Stable
internal class BackPeek {
    private var peeked by mutableFloatStateOf(0f)
    private val mover = MutatorMutex()

    /** From nought to one. */
    fun share(): Float = peeked

    /**
     * Follows one swipe to its end, or glides back when it is given up. A phone with a back button
     * has no swipe, and only the end.
     *
     * @param isStill asked for no animations: nothing peeks.
     * @param swipe tells how far it has come, from nought to one, until the finger lets go.
     */
    suspend fun follow(
        isStill: Boolean,
        onBack: () -> Unit,
        swipe: suspend (onProgress: (Float) -> Unit) -> Unit,
    ) {
        try {
            mover.mutate {
                swipe { if (!isStill) peeked = PeekEasing.transform(it) }
            }
        } catch (givenUp: CancellationException) {
            withContext(NonCancellable) { putBack() }
            throw givenUp
        }
        onBack()
    }

    /** What closed by the swipe is open again, and stands whole. */
    suspend fun reset() = mover.mutate { peeked = 0f }

    private suspend fun putBack() =
        mover.mutate {
            val spec = tween<Float>(ParaMotion.GENTLE_MS, easing = ParaMotion.enter)
            animate(peeked, 0f, animationSpec = spec) { value, _ -> peeked = value }
        }
}

/** Shrinks with the swipe, towards [origin]. */
internal fun Modifier.peeksWith(
    peek: BackPeek,
    origin: GraphicsLayerScope.() -> TransformOrigin,
): Modifier =
    graphicsLayer {
        transformOrigin = origin()
        scaleX = 1 - PEEK_SHRINKS_BY * peek.share()
        scaleY = scaleX
    }

/**
 * Closes something by Back, which the swipe lets peek first.
 *
 * @param what it closes. Another one stands whole, however far the last one had shrunk.
 */
@Composable
internal fun rememberBackPeek(
    what: Any?,
    isEnabled: Boolean,
    onBack: () -> Unit,
): BackPeek {
    val peek = remember(what) { BackPeek() }
    val isStill = LocalIsStill.current
    LaunchedEffect(peek, isEnabled) { if (isEnabled) peek.reset() }
    PredictiveBackHandler(isEnabled) { swipe ->
        peek.follow(isStill, onBack) { onProgress -> swipe.collect { onProgress(it.progress) } }
    }
    return peek
}
