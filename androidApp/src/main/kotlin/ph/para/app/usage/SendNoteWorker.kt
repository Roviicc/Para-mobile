package ph.para.app.usage

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.Operation
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.await
import androidx.work.workDataOf
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import ph.para.shared.data.FailedTries
import ph.para.shared.data.NextSending
import ph.para.shared.model.ManilaDay
import java.util.concurrent.TimeUnit
import kotlin.time.Clock

private const val NAME = "usage-note"
private const val FAILED_ON = "failed-on"
private const val FAILED_TIMES = "failed-times"

/** Sends one note when Android runs it, with a signal, and asks to be run for the next. */
class SendNoteWorker(
    context: Context,
    parameters: WorkerParameters,
) : CoroutineWorker(context, parameters),
    KoinComponent {
    private val notes: SendsNotes by inject()

    override suspend fun doWork(): Result {
        notes.send(failedTriesIn(inputData), isStopped = { isStopped })
        return Result.success()
    }
}

/** The one job that sends the notes. Android keeps it when the phone is started again. */
interface NoteWork {
    /** Leaves a job that is planned already as it is. */
    fun planIfNone(next: NextSending)

    /**
     * Called by the job itself, for the one after it.
     *
     * @param isToRunAgain Android stopped the job and would run it again. The next takes its place.
     */
    suspend fun planNext(
        next: NextSending,
        isToRunAgain: Boolean,
    )

    fun cancel()
}

/** The job as Android's WorkManager holds it. */
class WorkManagerNoteWork(
    private val context: Context,
) : NoteWork {
    override fun planIfNone(next: NextSending) {
        enqueue(next, ExistingWorkPolicy.KEEP)
    }

    override suspend fun planNext(
        next: NextSending,
        isToRunAgain: Boolean,
    ) {
        val policy =
            if (isToRunAgain) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.APPEND_OR_REPLACE
        enqueue(next, policy).await()
    }

    override fun cancel() {
        WorkManager.getInstance(context).cancelUniqueWork(NAME)
    }

    private fun enqueue(
        next: NextSending,
        policy: ExistingWorkPolicy,
    ): Operation {
        val withASignal =
            Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        val wait = (next.at - Clock.System.now()).inWholeMilliseconds.coerceAtLeast(0)
        val request =
            OneTimeWorkRequestBuilder<SendNoteWorker>()
                .setInitialDelay(wait, TimeUnit.MILLISECONDS)
                .setConstraints(withASignal)
                .setInputData(dataOf(next.failed))
                .build()
        return WorkManager.getInstance(context).enqueueUniqueWork(NAME, policy, request)
    }
}

internal fun dataOf(failed: FailedTries?): Data =
    if (failed == null) {
        Data.EMPTY
    } else {
        workDataOf(FAILED_ON to failed.day.date, FAILED_TIMES to failed.count)
    }

internal fun failedTriesIn(data: Data): FailedTries? =
    data.getString(FAILED_ON)?.let { FailedTries(ManilaDay(it), data.getInt(FAILED_TIMES, 0)) }
