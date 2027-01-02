package ph.para.app.controls

import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ph.para.app.R
import ph.para.app.design.CssEasings
import ph.para.app.design.Icon
import ph.para.app.design.ParaColors
import ph.para.app.design.ParaMotion
import ph.para.app.design.RoundButton
import ph.para.app.location.turnBetween

/**
 * "Where am I" (locator-button.tsx). Each look has a shape of its own, and not only a colour.
 *
 * @param heading which way the phone faces, in degrees clockwise from north. Null when it doesn't
 *   say, and then the map is never offered to be turned.
 */
@Composable
internal fun LocateButton(
    look: LocateLook,
    heading: () -> Float?,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentHeading by rememberUpdatedState(heading)
    val canTurn by remember { derivedStateOf { currentHeading() != null } }
    val name = stringResource(nextOf(look, canTurn))
    val now = nowOf(look)?.let { stringResource(it) }
    val words = if (now == null) name else stringResource(R.string.locate_now_and_next, now, name)
    Box(modifier) {
        RoundButton(words, size = 48.dp, onClick = onTap) {
            when (look) {
                LocateLook.Off -> {
                    Icon(R.drawable.ic_navigation_off, 28.dp, ParaColors.contentTertiary)
                }

                LocateLook.Away -> {
                    Icon(R.drawable.ic_navigation_outline, 24.dp, ParaColors.contentTertiary)
                }

                LocateLook.Following -> {
                    Arrow(heading)
                }

                LocateLook.Turning -> {
                    Icon(R.drawable.ic_navigation_compass, 48.dp, ParaColors.brandSurface)
                }
            }
        }
        // After the button, which would hide it from TalkBack.
        LocateAloud(look)
    }
}

/** North is up under it, so it points the way the phone faces. With no heading it points up. */
@Composable
private fun Arrow(heading: () -> Float?) {
    val to = heading() ?: 0f
    val turned = remember { Animatable(to) }
    LaunchedEffect(to) {
        // The short way round, also past north. Fast first, as each reading starts it again.
        val end = turned.value + turnBetween(turned.value, to)
        turned.animateTo(end, tween(ParaMotion.BASE_MS, easing = CssEasings.easeOut))
    }
    Icon(
        R.drawable.ic_navigation,
        24.dp,
        ParaColors.brandSurface,
        Modifier.graphicsLayer { rotationZ = turned.value },
    )
}

/** What the next tap does. */
@StringRes
private fun nextOf(
    look: LocateLook,
    canTurn: Boolean,
): Int =
    when (look) {
        LocateLook.Off -> R.string.locate_turn_on
        LocateLook.Away -> R.string.locate_show
        LocateLook.Following -> if (canTurn) R.string.locate_turn_map else R.string.locate_show
        LocateLook.Turning -> R.string.locate_put_north_up
    }

/** Where the map is now. Null while nobody knows where they are. */
@StringRes
private fun nowOf(look: LocateLook): Int? =
    when (look) {
        LocateLook.Off -> null
        LocateLook.Away -> R.string.locate_away
        LocateLook.Following -> R.string.locate_following
        LocateLook.Turning -> R.string.locate_turning
    }

/** Says each change once, whoever made it: a tap, a finger on the map, or the app (locator-aloud.tsx). */
@Composable
private fun LocateAloud(look: LocateLook) {
    var last by remember { mutableStateOf(look) }
    var said by remember { mutableStateOf<Int?>(null) }
    if (look != last) {
        val isNorthUpAgain = last == LocateLook.Turning && look == LocateLook.Following
        said = if (isNorthUpAgain) R.string.locate_north_is_up else nowOf(look)
        last = look
    }
    val words = said?.let { stringResource(it) }.orEmpty()
    // TalkBack passes over what has no size.
    Box(
        Modifier.size(1.dp).semantics {
            liveRegion = LiveRegionMode.Polite
            contentDescription = words
        },
    )
}
