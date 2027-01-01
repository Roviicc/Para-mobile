package ph.para.app.usage

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import ph.para.shared.model.UsageEvent
import kotlin.time.TimeSource

/**
 * Tells a trip that was read from one that was closed first. It knows that a trip is open, and never
 * which.
 *
 * All of it is called on the main thread.
 */
class TripWatch(
    private val count: (UsageEvent) -> Unit,
    private val scope: CoroutineScope,
    private val isInFront: StateFlow<Boolean>,
    private val time: TimeSource = TimeSource.Monotonic,
) {
    private val isDrawn = MutableStateFlow(false)

    /** Runs until the open trip has been read. */
    private var reading: Job? = null

    /**
     * The commuter opened a trip. Not for the same one turned round, nor for one that Back or Android
     * brought back.
     */
    fun onOpen() {
        onClose()
        isDrawn.value = false
        reading =
            scope.launch {
                combine(isInFront, isDrawn) { inFront, drawn -> inFront && drawn }
                    .awaitTrueFor(READ_AFTER, time)
                count(UsageEvent.TripLookedUp)
            }
    }

    /** Whether the open trip's own content is on its card, and not that it is being opened. */
    fun onDrawn(isDrawn: Boolean) {
        this.isDrawn.value = isDrawn
    }

    /** The trip was closed, or covered by what was opened next. */
    fun onClose() {
        val unread = reading?.takeIf { it.isActive } ?: return
        unread.cancel()
        count(UsageEvent.TripClosedEarly)
    }
}
