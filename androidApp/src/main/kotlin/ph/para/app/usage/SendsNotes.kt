package ph.para.app.usage

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import ph.para.shared.data.FailedTries
import ph.para.shared.data.UsageSending

/**
 * Has the notes sent in the background. Android keeps the work when the phone is started again.
 *
 * @param sending null for a build that sends nothing.
 * @param scope for as long as the app runs.
 */
class SendsNotes(
    private val work: NoteWork,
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
                if (first == null) work.cancel() else work.planIfNone(first)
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
            sending?.run(failed)?.let { work.planNext(it, isToRunAgain = isStopped()) }
        }
    }
}
