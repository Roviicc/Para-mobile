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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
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
import ph.para.app.design.fadesInWith
import ph.para.app.design.textStyle
import ph.para.app.sheet.OverSheet
import ph.para.app.sheet.Rise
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
    rise: Rise? = null,
) {
    OverSheet(
        title = stringResource(R.string.settings),
        isWide = isWide,
        onClose = onClose,
        modifier = modifier,
        rise = rise,
        foot = { if (!isWide) Box(Modifier.navigationBarsPadding()) },
    ) {
        // In sight for as long as a tap could still spend it.
        val canCome = state != null && state.kept == null && !state.isGone
        val size = (state?.offer as? Offer.Map)?.bytes?.takeIf { canCome }
        // Asked once more before the map goes.
        var isRemoving by rememberSaveable(state?.kept?.map?.sha256) { mutableStateOf(false) }
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val name = stringResource(R.string.offline_map)
            ParaText(
                size?.let {
                    stringResource(
                        R.string.offline_map_size,
                        name,
                        megabytes(it),
                    )
                } ?: name,
                Modifier.semantics { heading() },
                textStyle(ParaTextSizes.base, FontWeight.Medium),
            )
            // One line that is always here, so that TalkBack reads each change of it. How much has
            // come is left out of it, or TalkBack would never stop.
            val isProblem = state?.kept == null && state?.download is DownloadState.Failed
            val color = if (isProblem) ParaColors.contentError else ParaColors.contentQuaternary
            ParaText(
                standing(state, isRemoving),
                Modifier
                    .semantics { liveRegion = LiveRegionMode.Polite }
                    .fadesInWith(isRemoving),
                textStyle(ParaTextSizes.sm, color = color),
            )
            when {
                state == null -> Unit
                state.kept != null -> Removal(isRemoving, { isRemoving = it }, actions.onRemove)
                else -> Downloading(state, actions)
            }
        }
        if (state != null && size != null) {
            SwitchRow(
                stringResource(R.string.offline_wifi_only),
                isOn = state.isOnWifiOnly,
                onToggle = { actions.onWifiOnly(!state.isOnWifiOnly) },
            )
        }
    }
}

/** How the offline map stands, in a sentence. */
@Composable
private fun standing(
    state: OfflineMapState?,
    isRemoving: Boolean,
): String =
    when {
        state == null -> {
            stringResource(R.string.offline_asking)
        }

        state.kept != null && isRemoving -> {
            stringResource(R.string.offline_remove_sure)
        }

        state.kept != null -> {
            val day = dayOf(state.kept.map.builtAt)
            stringResource(R.string.offline_kept, megabytes(state.kept.storedBytes), day)
        }

        else -> {
            standing(state.download, state.offer)
        }
    }

@Composable
private fun standing(
    download: DownloadState,
    offer: Offer,
): String =
    when (download) {
        is DownloadState.Running -> {
            stringResource(R.string.offline_coming)
        }

        is DownloadState.Waiting -> {
            stringResource(
                when {
                    download.hasStopped && download.isOnWifiOnly -> R.string.offline_stopped_wifi
                    download.hasStopped -> R.string.offline_stopped
                    download.isOnWifiOnly -> R.string.offline_waiting_wifi
                    else -> R.string.offline_waiting
                },
            )
        }

        is DownloadState.Failed -> {
            stringResource(failure(download.why))
        }

        DownloadState.None -> {
            when (offer) {
                Offer.Asking -> stringResource(R.string.offline_asking)
                Offer.None -> stringResource(R.string.offline_none)
                Offer.Unknown -> stringResource(R.string.offline_unknown)
                is Offer.Map -> stringResource(R.string.offline_why)
            }
        }
    }

/** The server offered a map once, and had none when it was asked for. */
private val OfflineMapState.isGone: Boolean
    get() = download == DownloadState.Failed(DownloadFailure.NotOffered)

private fun failure(why: DownloadFailure): Int =
    when (why) {
        DownloadFailure.NotOffered -> R.string.offline_none
        DownloadFailure.NoRoom -> R.string.offline_no_room
        DownloadFailure.Broken -> R.string.offline_broken
    }

/** What can be done while the phone holds no map. */
@Composable
private fun Downloading(
    state: OfflineMapState,
    actions: OfflineMapActions,
) {
    when (val download = state.download) {
        is DownloadState.Running -> {
            Progress(download.doneBytes, download.totalBytes)
            CancelButton(actions.onRemove)
        }

        is DownloadState.Waiting -> {
            CancelButton(actions.onRemove)
        }

        is DownloadState.Failed, DownloadState.None -> {
            if (state.isGone) {
                // Asks the server afresh, whatever the copy of its offer on the phone says.
                PillButton(stringResource(R.string.try_again), actions.onDownload, isSmall = true)
            } else if (state.offer is Offer.Map) {
                PillButton(
                    stringResource(R.string.offline_download),
                    actions.onDownload,
                    voice = ButtonVoice.Primary,
                )
            } else if (state.offer == Offer.Unknown) {
                PillButton(stringResource(R.string.try_again), actions.onAskAgain, isSmall = true)
            }
        }
    }
}

/** How much has come, as a bar and in words. */
@Composable
private fun Progress(
    doneBytes: Long,
    totalBytes: Long,
) {
    // Its letters come first, and then the server says how large it is.
    if (totalBytes <= 0) return
    val part = doneBytes.toFloat() / totalBytes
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
                .fillMaxWidth(part)
                .fillMaxHeight()
                .background(ParaColors.brandSurface, CircleShape),
        )
    }
    ParaText(words, style = textStyle(ParaTextSizes.sm, color = ParaColors.contentQuaternary))
}

@Composable
private fun CancelButton(onCancel: () -> Unit) =
    PillButton(stringResource(R.string.cancel), onCancel, isSmall = true)

@Composable
private fun Removal(
    isRemoving: Boolean,
    onRemoving: (Boolean) -> Unit,
    onRemove: () -> Unit,
) {
    Box(Modifier.fadesInWith(isRemoving)) {
        if (isRemoving) {
            RemovalAnswers(onCancel = { onRemoving(false) }, onRemove)
        } else {
            val remove = stringResource(R.string.offline_remove)
            PillButton(remove, onClick = { onRemoving(true) }, isSmall = true)
        }
    }
}

/** Remove stands at the far end, out from under the finger that tapped the button before it. */
@Composable
private fun RemovalAnswers(
    onCancel: () -> Unit,
    onRemove: () -> Unit,
) {
    val secondTap = rememberSecondTap()
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        PillButton(
            stringResource(R.string.cancel),
            onClick = { secondTap.guard(onCancel) },
            voice = ButtonVoice.Plain,
            isSmall = true,
        )
        PillButton(
            stringResource(R.string.remove),
            onClick = { secondTap.guard(onRemove) },
            isSmall = true,
        )
    }
}

private const val BYTES_PER_MB = 1_000_000.0

/** As Android counts storage, a thousand to a thousand. */
private fun megabytes(bytes: Long): Int = (bytes / BYTES_PER_MB).roundToInt()

private fun dayOf(builtAt: Instant): String =
    DateTimeFormatter
        .ofLocalizedDate(FormatStyle.MEDIUM)
        .format(builtAt.toJavaInstant().atZone(ZoneId.of("Asia/Manila")))
