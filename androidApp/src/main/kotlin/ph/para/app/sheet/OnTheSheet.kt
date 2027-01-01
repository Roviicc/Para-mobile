package ph.para.app.sheet

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.util.lerp
import ph.para.app.design.ParaMotion
import kotlin.math.abs

/**
 * How high, in dp, what stands on the sheet stands. It goes with the sheet, and when another sheet
 * comes into sight it glides to that one's height, whether or not that sheet itself glides in.
 */
@Composable
internal fun rememberHeightOn(sheet: SheetState): () -> Float {
    var last by remember { mutableStateOf(sheet) }
    var from by remember { mutableFloatStateOf(0f) }
    // How much of the way from the last sheet to this one.
    var share by remember { mutableFloatStateOf(1f) }

    DisposableEffect(sheet) {
        if (last != sheet) {
            from = lerp(from, last.shownDp, share)
            // One that glides in itself takes them along.
            share = if (abs(sheet.shownDp - from) < 1) 1f else 0f
            last = sheet
        }
        onDispose {}
    }
    LaunchedEffect(sheet) {
        animate(share, 1f, animationSpec = tween(ParaMotion.SHEET_MS, easing = ParaMotion.enter)) {
            value,
            _,
            ->
            share = value
        }
    }
    return remember(sheet) { { lerp(from, sheet.shownDp, share) } }
}
