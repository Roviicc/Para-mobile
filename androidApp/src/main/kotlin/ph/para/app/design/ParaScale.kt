// Written by design-tokens/generate.py from Para's stylesheets. Change them there, not here.

package ph.para.app.design

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.ui.unit.dp

/** The website's type scale. */
internal object ParaTextSizes {
    val xs = TextSize(12f, 16f)
    val sm = TextSize(14f, 20f)
    val base = TextSize(17f, 24f)
    val lg = TextSize(18f, 28f)
    val xl = TextSize(20f, 28f)
    val xl2 = TextSize(24f, 32f)
    val xl3 = TextSize(28f, 36f)
    val xl4 = TextSize(36f, 40f)
    val xl5 = TextSize(48f, 48f)
    val xl6 = TextSize(60f, 60f)
    val xl7 = TextSize(72f, 72f)
    val xl8 = TextSize(96f, 96f)
    val xl9 = TextSize(128f, 128f)
    val baseLower = TextSize(16f, 24f)
    val smLower = TextSize(13f, 20f)
}

/** How round its corners are. */
internal object ParaRadii {
    val xs = 2.dp
    val sm = 4.dp
    val md = 6.dp
    val lg = 8.dp
    val xl = 12.dp
    val xl2 = 16.dp
    val xl3 = 24.dp
    val xl4 = 32.dp
    val xlLower = 10.dp
    val xl2Upper = 20.dp
}

/** How long its moves take, and how they start and land. */
internal object ParaMotion {
    const val INSTANT_MS = 100
    const val QUICK_MS = 150
    const val BASE_MS = 200
    const val GENTLE_MS = 300
    const val SHEET_MS = 313
    const val TURN_MS = 500
    const val SLOW_MS = 450
    const val PILL_MS = 390
    const val PILL_QUICK_MS = 195
    val enter = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
    val exit = CubicBezierEasing(0.55f, 0f, 1f, 0.45f)
    val move = CubicBezierEasing(0.65f, 0f, 0.35f, 1f)
    val pill = CubicBezierEasing(0.34f, 1.45f, 0.64f, 1f)
}
