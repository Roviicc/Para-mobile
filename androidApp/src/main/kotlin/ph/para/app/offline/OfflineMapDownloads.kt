package ph.para.app.offline

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.concurrent.TimeUnit

private const val DOWNLOAD = "offline-map"
private const val REFRESH = "offline-map-refresh"
private const val AGAIN_AFTER_SECONDS = 30L
private const val REFRESH_EVERY_DAYS = 30L

/** Starts and stops the offline map's download, which goes on while the app is closed. */
interface OfflineMapDownloads {
    val state: Flow<DownloadState>

    /** Starts it, or goes on with it on another kind of signal. */
    fun start(isOnWifiOnly: Boolean)

    /** Stops it, and the monthly one. */
    fun stop()
}

/** The downloads as WorkManager runs them. */
class WorkManagerDownloads(
    context: Context,
) : OfflineMapDownloads {
    private val work = WorkManager.getInstance(context)

    override val state: Flow<DownloadState> =
        work.getWorkInfosForUniqueWorkFlow(DOWNLOAD).map { infos ->
            infos.lastOrNull()?.let(::stateOf) ?: DownloadState.None
        }

    override fun start(isOnWifiOnly: Boolean) {
        val signal = if (isOnWifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED
        val request =
            OneTimeWorkRequestBuilder<OfflineMapWorker>()
                .setConstraints(
                    Constraints.Builder().setRequiredNetworkType(signal).build(),
                ).setBackoffCriteria(BackoffPolicy.LINEAR, AGAIN_AFTER_SECONDS, TimeUnit.SECONDS)
                .build()
        // In place of the one before, which goes on from where it was.
        work.enqueueUniqueWork(DOWNLOAD, ExistingWorkPolicy.REPLACE, request)
    }

    override fun stop() {
        work.cancelUniqueWork(DOWNLOAD)
        work.cancelUniqueWork(REFRESH)
    }
}

internal fun stateOf(info: WorkInfo): DownloadState {
    val isOnWifiOnly = info.constraints.requiredNetworkType == NetworkType.UNMETERED
    return when (info.state) {
        WorkInfo.State.ENQUEUED, WorkInfo.State.BLOCKED -> {
            DownloadState.Waiting(isOnWifiOnly, hasStopped = info.runAttemptCount > 0)
        }

        WorkInfo.State.RUNNING -> {
            DownloadState.Running(
                isOnWifiOnly,
                doneBytes = info.progress.getLong(DONE_BYTES, 0),
                totalBytes = info.progress.getLong(TOTAL_BYTES, 0),
            )
        }

        WorkInfo.State.FAILED -> {
            val why = info.outputData.getString(WHY)
            DownloadState.Failed(
                // One with no word of why broke in a way nobody foresaw.
                DownloadFailure.entries.find { it.name == why } ?: DownloadFailure.Broken,
            )
        }

        WorkInfo.State.SUCCEEDED, WorkInfo.State.CANCELLED -> {
            DownloadState.None
        }
    }
}

/** The tiles are built anew each month. Only on Wi-Fi, whatever the first download came over. */
internal fun scheduleMonthlyRefresh(context: Context) {
    val whenItIsCheap =
        Constraints
            .Builder()
            .setRequiredNetworkType(NetworkType.UNMETERED)
            .setRequiresBatteryNotLow(true)
            .build()
    val request =
        PeriodicWorkRequestBuilder<OfflineMapWorker>(REFRESH_EVERY_DAYS, TimeUnit.DAYS)
            .setInitialDelay(REFRESH_EVERY_DAYS, TimeUnit.DAYS)
            .setInputData(workDataOf(IS_REFRESH to true))
            .setConstraints(whenItIsCheap)
            .build()
    WorkManager
        .getInstance(context)
        .enqueueUniquePeriodicWork(REFRESH, ExistingPeriodicWorkPolicy.UPDATE, request)
}
