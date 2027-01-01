package ph.para.app.loader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import ph.para.app.R
import ph.para.app.design.CssEasings
import ph.para.app.design.ParaColors
import ph.para.app.design.ParaMotion
import ph.para.app.design.ParaText
import ph.para.app.design.ParaTextSizes
import ph.para.app.design.textStyle
import ph.para.app.map.MapRoom
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** A start quicker than this never flashes the jeepney. */
private val JEEPNEY_AFTER = 500.milliseconds
private val SLOW_AFTER = 8.seconds

/** Under a card that leaves less of the map than this, it stands as if there were so much. */
private val LEAST_ROOM = 260.dp

private const val FAINTEST = 0.01f

/**
 * The website's loader, over the map until it is drawn: its words at once, and its jeepney once the
 * wait is long enough to see it.
 *
 * @param room what is covered, so that it stands in the middle of the rest.
 */
@Composable
internal fun MapLoader(
    isLoading: Boolean,
    room: MapRoom,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val bottom = minOf(room.bottom, (maxHeight - LEAST_ROOM).coerceAtLeast(0.dp))
        InTheMiddle(
            isLoading,
            Modifier.padding(start = room.left, top = room.top, bottom = bottom),
        )
    }
}

@Composable
private fun InTheMiddle(
    isLoading: Boolean,
    modifier: Modifier,
) {
    Box(
        modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        // Here before there are words, or TalkBack would not read them as they come. Only as large
        // as they are, or it would hide the map under it from TalkBack.
        Box(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
            AnimatedVisibility(
                visible = isLoading,
                enter = EnterTransition.None,
                exit = fadeOut(tween(ParaMotion.BASE_MS, easing = CssEasings.easeIn)),
            ) {
                Column(
                    Modifier.widthIn(max = 320.dp).padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    ArrivingJeepney()
                    Words()
                }
            }
        }
    }
}

@Composable
private fun ArrivingJeepney() {
    val come = remember { Animatable(0f) }
    LaunchedEffect(come) {
        delay(JEEPNEY_AFTER)
        come.animateTo(1f, tween(ParaMotion.BASE_MS, easing = CssEasings.easeOut))
    }
    Jeepney(Modifier.graphicsLayer { alpha = come.value })
}

/** Other words after a while, which fade in where the first ones were. */
@Composable
private fun Words() {
    var isSlow by remember { mutableStateOf(false) }
    val come = remember { Animatable(1f) }
    LaunchedEffect(come) {
        delay(SLOW_AFTER)
        come.snapTo(0f)
        isSlow = true
        come.animateTo(1f, tween(ParaMotion.QUICK_MS, easing = CssEasings.easeOut))
    }
    ParaText(
        stringResource(if (isSlow) R.string.map_loading_slow else R.string.map_loading),
        // Never quite out of sight, or TalkBack would pass over them as they change.
        Modifier.graphicsLayer { alpha = come.value.coerceAtLeast(FAINTEST) },
        textStyle(ParaTextSizes.sm, color = ParaColors.textSecondary)
            .copy(textAlign = TextAlign.Center),
    )
}
