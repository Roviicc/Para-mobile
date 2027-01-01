package ph.para.app.offline

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ph.para.app.R
import ph.para.app.design.ParaColors
import ph.para.app.design.ParaMotion
import ph.para.app.design.ParaText
import ph.para.app.design.ParaTextSizes
import ph.para.app.design.textStyle

/** How much has come, as a bar that glides to each new amount, and in words. */
@Composable
internal fun DownloadProgress(
    doneBytes: Long,
    totalBytes: Long,
) {
    // Its letters come first, and then the server says how large it is.
    if (totalBytes <= 0) return
    val part = doneBytes.toFloat() / totalBytes
    // The first amount is not glided to, so a download that goes on appears where it was.
    val shownPart =
        animateFloatAsState(
            part,
            tween(ParaMotion.GENTLE_MS, easing = ParaMotion.enter),
            label = "download",
        )
    val words =
        stringResource(R.string.offline_progress, megabytes(doneBytes), megabytes(totalBytes))
    Box(
        Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(CircleShape)
            .background(ParaColors.brandRingTrack)
            .drawBehind {
                // Read as it is drawn, so that a glide lays nothing out again.
                val done = size.copy(width = size.width * shownPart.value)
                drawRoundRect(
                    ParaColors.brandSurface,
                    size = done,
                    cornerRadius =
                        CornerRadius(size.height / 2),
                )
            }.semantics { progressBarRangeInfo = ProgressBarRangeInfo(part, 0f..1f) },
    )
    ParaText(words, style = textStyle(ParaTextSizes.sm, color = ParaColors.contentQuaternary))
}
