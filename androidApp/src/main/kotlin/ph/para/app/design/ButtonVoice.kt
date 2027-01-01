package ph.para.app.design

import androidx.compose.ui.graphics.Color

/** The website's voices for a button. */
internal enum class ButtonVoice(
    val rest: Color,
    val pressed: Color,
    val words: Color,
    val restShadows: List<ShadowLayer>,
    val pressedShadows: List<ShadowLayer>,
) {
    Primary(
        rest = ParaColors.brandSurface,
        pressed = ParaColors.brandSurfaceSecondary,
        words = ParaColors.contentInverse,
        restShadows = ParaShadows.primaryButtonRest,
        pressedShadows = ParaShadows.primaryButtonPressed,
    ),
    Secondary(
        rest = ParaColors.surfaceTertiary,
        pressed = ParaColors.surfaceQuaternary,
        words = ParaColors.contentPrimary,
        restShadows = ParaShadows.specialButtonRest,
        pressedShadows = ParaShadows.specialButtonPressed,
    ),
    Plain(
        rest = Color.Transparent,
        pressed = Color.Transparent,
        words = ParaColors.contentPrimary,
        restShadows = emptyList(),
        pressedShadows = emptyList(),
    ),
}
