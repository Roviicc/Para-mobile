package ph.para.app.design

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** What a button can't do yet is drawn paler, as on the website. */
private const val DISABLED_ALPHA = 0.6f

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

/** A button's words in a pill. */
@Composable
internal fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    voice: ButtonVoice = ButtonVoice.Secondary,
    isSmall: Boolean = false,
    isEnabled: Boolean = true,
) {
    val room =
        if (isSmall) {
            PaddingValues(horizontal = 12.dp, vertical = 6.dp)
        } else {
            PaddingValues(horizontal = 16.dp, vertical = 8.dp)
        }
    val size = if (isSmall) ParaTextSizes.sm else ParaTextSizes.base
    Pressable(onClick, voice, modifier, isEnabled) {
        ParaText(
            text,
            Modifier.padding(room),
            textStyle(size, FontWeight.Medium, color = voice.words),
        )
    }
}

/** A round button that holds only a picture, so its name is for TalkBack. */
@Composable
internal fun RoundButton(
    name: String,
    size: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Pressable(
        onClick = onClick,
        voice = ButtonVoice.Secondary,
        modifier = modifier.semantics { contentDescription = name },
    ) {
        Box(Modifier.size(size), contentAlignment = Alignment.Center) { content() }
    }
}

@Composable
internal fun RoundIconButton(
    name: String,
    @DrawableRes icon: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    iconSize: Dp = 28.dp,
) {
    RoundButton(name, size, onClick, modifier) { Icon(icon, iconSize, ParaColors.contentPrimary) }
}

@Composable
private fun Pressable(
    onClick: () -> Unit,
    voice: ButtonVoice,
    modifier: Modifier = Modifier,
    isEnabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val presses = remember { MutableInteractionSource() }
    val isPressed by presses.collectIsPressedAsState()
    Box(
        modifier
            .alpha(if (isEnabled) 1f else DISABLED_ALPHA)
            .surface(
                shape = CircleShape,
                color = if (isPressed) voice.pressed else voice.rest,
                shadows = if (isPressed) voice.pressedShadows else voice.restShadows,
            ).clickable(presses, indication = null, isEnabled, role = Role.Button) { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}
