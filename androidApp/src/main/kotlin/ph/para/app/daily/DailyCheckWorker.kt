package ph.para.app.daily

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.util.concurrent.TimeUnit

private const val NAME = "daily-check"

/** Longer than any wait a server that refuses asks for, so a second asking is never too soon. */
private const val AGAIN_AFTER_MINUTES = 30L

/** Runs the [DailyCheck] when Android finds a good moment for it. */
class DailyCheckWorker(
    context: Context,
    parameters: WorkerParameters,
) : CoroutineWorker(context, parameters),
    KoinComponent {
    private val check: DailyCheck by inject()

    override suspend fun doWork(): Result = if (check.run()) Result.success() else Result.retry()
}

/**
 * Has the check run once a day, with a signal and not on a low battery. The first is a day from now:
 * the app asks for itself each time it is opened.
 */
internal fun scheduleDailyCheck(context: Context) {
    val whenItIsCheap =
        Constraints
            .Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .setRequiresBatteryNotLow(true)
            .build()
    val request =
        PeriodicWorkRequestBuilder<DailyCheckWorker>(repeatInterval = 1, TimeUnit.DAYS)
            .setInitialDelay(1, TimeUnit.DAYS)
            .setConstraints(whenItIsCheap)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, AGAIN_AFTER_MINUTES, TimeUnit.MINUTES)
            .build()
    // Keeps the day's turn it already has, and takes what a new version of the app changed.
    WorkManager
        .getInstance(context)
        .enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
}
