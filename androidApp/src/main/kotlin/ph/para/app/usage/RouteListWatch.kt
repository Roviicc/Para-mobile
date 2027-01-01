package ph.para.app.usage

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import ph.para.shared.model.UsageEvent
import kotlin.time.TimeSource

/**
 * Tells that a card of routes was read: the routes under a finger, or a hintuan's. The routes near
 * are never told of, as they would say that the commuter is near one.
 */
class RouteListWatch(
    private val count: (UsageEvent) -> Unit,
    private val scope: CoroutineScope,
    private val isInFront: StateFlow<Boolean>,
    private val time: TimeSource = TimeSource.Monotonic,
) {
    private var reading: Job? = null

    /** A card with a route on it is up. */
    fun onShow() {
        reading?.cancel()
        reading =
            scope.launch {
                isInFront.awaitTrueFor(READ_AFTER, time)
                count(UsageEvent.RoutesSeen)
            }
    }

    fun onHide() {
        reading?.cancel()
    }
}
