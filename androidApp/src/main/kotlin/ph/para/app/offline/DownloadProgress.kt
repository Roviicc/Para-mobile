package ph.para.app.offline

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
    // First in sight, it stands where the download is: one that goes on never starts from nought.
    val shownPart by animateFloatAsState(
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
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo(part, 0f..1f) },
    ) {
        Box(
            Modifier
                .fillMaxWidth(shownPart)
                .fillMaxHeight()
                .background(ParaColors.brandSurface, CircleShape),
        )
    }
    ParaText(words, style = textStyle(ParaTextSizes.sm, color = ParaColors.contentQuaternary))
}
