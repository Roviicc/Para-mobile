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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import ph.para.shared.data.FailedTries
import ph.para.shared.data.NextSending
import ph.para.shared.data.UsageSending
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

/**
 * Has the notes sent in the background. Android keeps the work when the phone is started again.
 *
 * @param sending null for a build that sends nothing.
 * @param scope for as long as the app runs.
 */
class SendsNotes(
    private val context: Context,
    private val sending: UsageSending?,
    private val scope: CoroutineScope,
) {
    private val oneAtATime = Mutex()

    /**
     * The app was opened, so there will be a day to send. Work that is planned already stays as it
     * is. Work that the phone lost is planned anew. With the counts turned off, none is left.
     *
     * After a note that is on its way, as the next is planned once that has its answer.
     */
    fun plan() {
        scope.launch {
            oneAtATime.withLock {
                val first = sending?.first()
                if (first == null) {
                    WorkManager.getInstance(context).cancelUniqueWork(NAME)
                } else {
                    enqueue(first, ExistingWorkPolicy.KEEP)
                }
            }
        }
    }

    /**
     * Called by the work itself, so the next is put after it: in its place, it would be stopped.
     *
     * Android stops the work when the signal goes, and runs it again the moment it is back. A note
     * on its way then is seen through all the same, and the next is put in place of that second run,
     * or a poor signal would send it over and over. That run may have begun by then, and waits here.
     */
    suspend fun send(
        failed: FailedTries?,
        isStopped: () -> Boolean,
    ) = oneAtATime.withLock {
        // Replaced while it waited, or not begun: Android runs it again itself.
        if (isStopped()) return@withLock
        withContext(NonCancellable) {
            sending?.run(failed)?.let {
                val isToRunAgain = isStopped()
                enqueue(
                    it,
                    if (isToRunAgain) {
                        ExistingWorkPolicy.REPLACE
                    } else {
                        ExistingWorkPolicy.APPEND_OR_REPLACE
                    },
                ).await()
            }
        }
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
