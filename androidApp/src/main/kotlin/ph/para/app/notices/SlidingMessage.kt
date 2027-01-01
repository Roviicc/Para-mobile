package ph.para.app.notices

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.IntOffset
import ph.para.app.design.ParaMotion

private val arrives = tween<IntOffset>(ParaMotion.GENTLE_MS, easing = ParaMotion.enter)
private val appears = tween<Float>(ParaMotion.GENTLE_MS, easing = ParaMotion.enter)
private val leaves = tween<IntOffset>(ParaMotion.QUICK_MS, easing = ParaMotion.exit)
private val fades = tween<Float>(ParaMotion.QUICK_MS, easing = ParaMotion.exit)

/**
 * A message in its place at the top of the map. It slides down from over its place as it comes, and
 * back up as it goes. Another one waits until the one before has left.
 *
 * @param message null once there is nothing to say.
 */
@Composable
internal fun SlidingMessage(message: Message?) {
    // Turning the phone brings none of them in again.
    var hasCome by rememberSaveable { mutableStateOf(false) }
    val slide = remember { MutableTransitionState(hasCome) }
    hasCome = slide.currentState
    var shown by remember { mutableStateOf(message) }
    val isSame = message != null && message.title == shown?.title
    val hasLeft = slide.isIdle && !slide.currentState
    // The same message may do something else now, or say why in other words.
    if (isSame || (hasLeft && message != null)) shown = message
    slide.targetState = message != null && (isSame || hasLeft)
    AnimatedVisibility(
        visibleState = slide,
        enter = slideInVertically(arrives) { -it } + fadeIn(appears),
        exit = slideOutVertically(leaves) { -it } + fadeOut(fades),
    ) {
        shown?.let { MessageCard(it) }
    }
}
