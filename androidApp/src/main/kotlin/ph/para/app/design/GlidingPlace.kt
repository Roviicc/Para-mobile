package ph.para.app.design

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent

/**
 * Glides up or down to its new place when what stands over it comes or goes. At once with no
 * animations.
 */
@Composable
internal fun Modifier.glidesToItsPlace(): Modifier {
    if (LocalIsStill.current) return this
    // Null until it is first placed, where it simply stands.
    var place by remember { mutableStateOf<Float?>(null) }
    val drawnAt = remember { Animatable(0f) }
    var hasStood by remember { mutableStateOf(false) }
    LaunchedEffect(place) {
        val to = place ?: return@LaunchedEffect
        if (hasStood) {
            drawnAt.animateTo(to, tween(ParaMotion.GENTLE_MS, easing = ParaMotion.enter))
        } else {
            drawnAt.snapTo(to)
            hasStood = true
        }
    }
    return onPlaced { place = it.positionInParent().y }
        .graphicsLayer { translationY = if (hasStood) drawnAt.value - (place ?: 0f) else 0f }
}
