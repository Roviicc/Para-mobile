package ph.para.app.usage

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import ph.para.shared.model.UsageEvent
import kotlin.time.TimeSource

/**
 * Tells that no route was near the commuter, at most once an open. That one was is told to nobody,
 * as it would say where they are.
 */
class NoneNearWatch(
    private val count: (UsageEvent) -> Unit,
    private val scope: CoroutineScope,
    private val front: AppFront,
    private val time: TimeSource = TimeSource.Monotonic,
) {
    private var askedIn = 0
    private var isEmpty = false
    private var waiting: Job? = null

    /**
     * The routes near the commuter's own place were worked out, with no filter on. The open's first
     * list is given a while, as the phone may only be finding out where it is.
     */
    fun onList(isEmpty: Boolean) {
        this.isEmpty = isEmpty
        if (askedIn == front.openNumber) return
        askedIn = front.openNumber
        waiting?.cancel()
        waiting =
            scope.launch {
                front.isInFront.awaitTrueFor(READ_AFTER, time)
                if (this@NoneNearWatch.isEmpty) count(UsageEvent.NoneNear)
            }
    }

    /**
     * The phone is finding out anew where the commuter is. A list from where they were before the app
     * was last left says nothing of this open, so the next is taken for its first.
     */
    fun onPlaceLost() {
        val undecided = waiting?.takeIf { it.isActive } ?: return
        undecided.cancel()
        askedIn = 0
    }
}
