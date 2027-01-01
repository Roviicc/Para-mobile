package ph.para.app.design

import androidx.compose.animation.core.CubicBezierEasing

/** CSS's own curves, for what the website moves with no token of its own. */
internal object CssEasings {
    val easeIn = CubicBezierEasing(0.42f, 0f, 1f, 1f)
    val easeOut = CubicBezierEasing(0f, 0f, 0.58f, 1f)
    val easeInOut = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)
}
