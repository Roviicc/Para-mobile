package ph.para.app.design

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer

/**
 * Fades what it is on in, each time [shown] becomes another. What is there from the start is simply
 * there, and so is everything with no animations.
 */
@Composable
internal fun Modifier.fadesInWith(shown: Any?): Modifier {
    val isStill = LocalIsStill.current
    val fades = remember { Fades() }
    val fade = remember(shown) { fades.next(isStill) }
    LaunchedEffect(
        fade,
    ) { fade.animateTo(1f, tween(ParaMotion.GENTLE_MS, easing = ParaMotion.enter)) }
    return graphicsLayer {
        alpha = fade.value
        // A layer of its own would cut a button's shadow off at its edges.
        compositingStrategy = CompositingStrategy.ModulateAlpha
    }
}

/** Starts each fade at nought before it is first drawn, or it would be seen whole for a frame. */
internal class Fades {
    private var isFirst = true

    fun next(isStill: Boolean): Animatable<Float, AnimationVector1D> {
        val isThere = isFirst || isStill
        isFirst = false
        return Animatable(if (isThere) 1f else 0f)
    }
}
