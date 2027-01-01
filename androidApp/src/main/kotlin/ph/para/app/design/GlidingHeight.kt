package ph.para.app.design

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Glides to its new height when what it holds changes, as a sheet does. At once with no animations. */
@Composable
internal fun Modifier.glidesInHeight(): Modifier {
    if (LocalIsStill.current) return this
    return animateContentSize(tween(ParaMotion.SHEET_MS, easing = ParaMotion.enter))
}
