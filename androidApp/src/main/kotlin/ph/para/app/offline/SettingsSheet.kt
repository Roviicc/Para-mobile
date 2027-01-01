package ph.para.app.offline

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ph.para.app.R
import ph.para.app.design.ButtonVoice
import ph.para.app.design.ParaColors
import ph.para.app.design.ParaText
import ph.para.app.design.ParaTextSizes
import ph.para.app.design.PillButton
import ph.para.app.design.SwitchRow
import ph.para.app.design.textStyle
import ph.para.app.sheet.OverSheet
import ph.para.shared.data.KeptOfflineMap
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.roundToInt
import kotlin.time.Instant
import kotlin.time.toJavaInstant

/** The app's settings: the map for use with no signal. */
@Composable
internal fun SettingsSheet(
    state: OfflineMapState?,
    actions: OfflineMapActions,
    isWide: Boolean,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OverSheet(
        title = stringResource(R.string.settings),
        isWide = isWide,
        onClose = onClose,
        modifier = modifier,
        foot = { if (!isWide) Box(Modifier.navigationBarsPadding()) },
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            ParaText(
                stringResource(R.string.offline_map),
                Modifier.semantics { heading() },
                textStyle(ParaTextSizes.base, FontWeight.Medium),
            )
            when {
                state == null -> Words(stringResource(R.string.offline_asking))
                state.kept != null -> Kept(state.kept, actions.onRemove)
                else -> NotKept(state, actions)
            }
        }
        if (state != null && state.kept == null && state.offer is Offer.Map) {
            SwitchRow(
                stringResource(R.string.offline_wifi_only),
                isOn = state.isOnWifiOnly,
                onToggle = { actions.onWifiOnly(!state.isOnWifiOnly) },
            )
        }
    }
}

@Composable
private fun NotKept(
    state: OfflineMapState,
    actions: OfflineMapActions,
) {
    when (val download = state.download) {
        is DownloadState.Running -> {
            Coming(download.doneBytes, download.totalBytes, actions.onRemove)
        }

        is DownloadState.Waiting -> {
            val isForWifi = download.isOnWifiOnly
            val words = if (isForWifi) R.string.offline_waiting_wifi else R.string.offline_waiting
            Words(stringResource(words), Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            CancelButton(actions.onRemove)
        }

        is DownloadState.Failed -> {
            Words(stringResource(failure(download.why)), isProblem = true)
            Offered(state.offer, actions)
        }

        DownloadState.None -> {
            Offered(state.offer, actions)
        }
    }
}

@Composable
private fun Offered(
    offer: Offer,
    actions: OfflineMapActions,
) {
    when (offer) {
        Offer.Asking -> {
            Words(stringResource(R.string.offline_asking))
        }

        Offer.None -> {
            Words(stringResource(R.string.offline_none))
        }

        Offer.Unknown -> {
            Words(stringResource(R.string.offline_unknown))
            PillButton(stringResource(R.string.try_again), actions.onAskAgain, isSmall = true)
        }

        is Offer.Map -> {
            Words(stringResource(R.string.offline_why, megabytes(offer.bytes)))
            PillButton(
                stringResource(R.string.offline_download),
                actions.onDownload,
                Modifier.padding(top = 8.dp),
                voice = ButtonVoice.Primary,
            )
        }
    }
}

/** How much has come, as a bar and in words. */
@Composable
private fun Coming(
    doneBytes: Long,
    totalBytes: Long,
    onCancel: () -> Unit,
) {
    val part = if (totalBytes > 0) doneBytes.toFloat() / totalBytes else 0f
    val name = stringResource(R.string.offline_coming)
    Box(
        Modifier
            .padding(vertical = 8.dp)
            .fillMaxWidth()
            .height(6.dp)
            .clip(CircleShape)
            .background(ParaColors.brandRingTrack)
            .semantics {
                contentDescription = name
                progressBarRangeInfo = ProgressBarRangeInfo(part, 0f..1f)
            },
    ) {
        Box(
            Modifier
                .fillMaxWidth(part)
                .fillMaxHeight()
                .background(ParaColors.brandSurface, CircleShape),
        )
    }
    if (totalBytes > 0) {
        val (done, total) = megabytes(doneBytes) to megabytes(totalBytes)
        Words(stringResource(R.string.offline_progress, done, total))
    } else {
        Words(name)
    }
    CancelButton(onCancel)
}

@Composable
private fun CancelButton(onCancel: () -> Unit) =
    PillButton(
        stringResource(R.string.cancel),
        onCancel,
        Modifier.padding(top = 8.dp),
        isSmall = true,
    )

@Composable
private fun Kept(
    kept: KeptOfflineMap,
    onRemove: () -> Unit,
) {
    var isAsked by rememberSaveable { mutableStateOf(false) }
    val stored = megabytes(kept.storedBytes)
    Words(stringResource(R.string.offline_kept, stored, dayOf(kept.map.builtAt)))
    if (!isAsked) {
        PillButton(
            stringResource(R.string.offline_remove),
            onClick = { isAsked = true },
            modifier = Modifier.padding(top = 8.dp),
            isSmall = true,
        )
        return
    }
    Words(
        stringResource(R.string.offline_remove_sure),
        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
    Row(
        Modifier.padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PillButton(stringResource(R.string.remove), onRemove, isSmall = true)
        PillButton(
            stringResource(R.string.cancel),
            onClick = { isAsked = false },
            voice = ButtonVoice.Plain,
            isSmall = true,
        )
    }
}

@Composable
private fun Words(
    words: String,
    modifier: Modifier = Modifier,
    isProblem: Boolean = false,
) {
    val color = if (isProblem) ParaColors.contentError else ParaColors.contentQuaternary
    ParaText(words, modifier, textStyle(ParaTextSizes.sm, color = color))
}

private fun failure(why: DownloadFailure): Int =
    when (why) {
        DownloadFailure.NotOffered -> R.string.offline_none
        DownloadFailure.NoRoom -> R.string.offline_no_room
        DownloadFailure.Broken -> R.string.offline_broken
    }

private const val BYTES_PER_MB = 1_000_000.0

/** As Android counts storage, a thousand to a thousand. */
private fun megabytes(bytes: Long): Int = (bytes / BYTES_PER_MB).roundToInt()

private fun dayOf(builtAt: Instant): String =
    DateTimeFormatter
        .ofLocalizedDate(FormatStyle.MEDIUM)
        .format(builtAt.toJavaInstant().atZone(ZoneId.of("Asia/Manila")))
