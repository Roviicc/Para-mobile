package ph.para.app.offline

import android.content.Context
import androidx.work.CoroutineWorker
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
        if (isRefresh && source.kept.value == null) return Result.success()
        return when (val result = download()) {
            DownloadResult.Done -> {
                if (!isRefresh) scheduleMonthlyRefresh(context)
                Result.success()
            }

            is DownloadResult.Stopped -> {
                Result.retry()
            }

            DownloadResult.NotOffered, DownloadResult.NoRoom, DownloadResult.Broken -> {
                Result.failure(workDataOf(WHY to DownloadFailure.of(result)?.name))
            }
        }
    }

    /** Waits here while the server is asked too often: Android would start it again too soon. */
    private suspend fun download(): DownloadResult {
        while (true) {
            val result =
                source.download {
                    setProgress(
                        workDataOf(DONE_BYTES to it.doneBytes, TOTAL_BYTES to it.totalBytes),
                    )
                }
            val wait = (result as? DownloadResult.Stopped)?.askAgainIn ?: return result
            delay(wait)
        }
    }
}
