package ph.para.app.offline

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ListenableWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import kotlinx.coroutines.delay
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import ph.para.shared.data.DownloadResult
import ph.para.shared.data.OfflineMapSource

/** What the work says of itself while it runs, and why it failed. */
internal const val DONE_BYTES = "done"
internal const val TOTAL_BYTES = "total"
internal const val WHY = "why"

/** Set for the monthly work, which brings a map up to date and never downloads a first one. */
internal const val IS_REFRESH = "is-refresh"

/**
 * Downloads the offline map. Android may stop it at any time, after ten minutes at the latest or as
 * the signal goes, and starts it again when it can. It then goes on from where it was.
 */
class OfflineMapWorker(
    private val context: Context,
    parameters: WorkerParameters,
) : CoroutineWorker(context, parameters),
    KoinComponent {
    private val source: OfflineMapSource by inject()

    override suspend fun doWork(): Result {
        source.load()
        val isRefresh = inputData.getBoolean(IS_REFRESH, false)
        // Removed since. There is nothing to bring up to date.
        if (isRefresh && !isWorthRefreshing(source)) return Result.success()
        val result = download()
        if (result == DownloadResult.Done && !isRefresh) scheduleMonthlyRefresh(context)
        return outcomeOf(result)
    }

    /** Waits here while the server is asked too often: Android would start it again too soon. */
    private suspend fun download(): DownloadResult =
        patiently {
            source.download {
                setProgress(workDataOf(DONE_BYTES to it.doneBytes, TOTAL_BYTES to it.totalBytes))
            }
        }
}

/** One that an updated app can't draw is brought up to date too, and can be drawn again. */
internal fun isWorthRefreshing(source: OfflineMapSource): Boolean =
    source.kept.value != null || source.lacksLetters

/** Downloads again for as long as the server says to ask later, once each wait is over. */
internal suspend fun patiently(download: suspend () -> DownloadResult): DownloadResult {
    while (true) {
        val result = download()
        delay((result as? DownloadResult.Stopped)?.askAgainIn ?: return result)
    }
}

/** What WorkManager is to do next. Only a download that can go on is started again by itself. */
internal fun outcomeOf(result: DownloadResult): ListenableWorker.Result =
    when (result) {
        DownloadResult.Done -> {
            ListenableWorker.Result.success()
        }

        is DownloadResult.Stopped -> {
            ListenableWorker.Result.retry()
        }

        DownloadResult.NotOffered, DownloadResult.NoRoom, DownloadResult.Broken -> {
            ListenableWorker.Result.failure(workDataOf(WHY to DownloadFailure.of(result)?.name))
        }
    }
