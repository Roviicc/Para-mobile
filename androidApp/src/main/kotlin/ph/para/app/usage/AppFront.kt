package ph.para.app.usage

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import ph.para.shared.model.ManilaDay
import ph.para.shared.model.UsageEvent
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

private val NEW_OPEN_AFTER = 30.minutes

/**
 * Whether the app is in front, and when that makes a new open.
 *
 * @param sinceBoot a clock that goes on while the phone sleeps.
 */
class AppFront(
    private val count: (UsageEvent) -> Unit,
    private val mapLoad: MapLoadWatch,
    private val sinceBoot: () -> Duration,
    private val today: () -> ManilaDay,
) {
    private val mutableIsInFront = MutableStateFlow(false)
    val isInFront: StateFlow<Boolean> = mutableIsInFront.asStateFlow()

    /** Goes up with each open. The day's first is one, however short the absence. */
    var openNumber = 0
        private set

    private var leftAt: Duration? = null
    private var lastDay: ManilaDay? = null

    /**
     * @param leftBefore when the app was left, by [sinceBoot], where Android has ended it since and
     *   now puts it back. Null for one that starts anew.
     */
    fun onStart(leftBefore: Duration?) {
        // A phone that was only turned never left.
        if (isInFront.value) return
        val isFreshStart = openNumber == 0
        val left = leftAt ?: leftBefore
        val isNewOpen = left == null || sinceBoot() - left >= NEW_OPEN_AFTER
        val day = today()
        if (isNewOpen || isFreshStart || day != lastDay) openNumber++
        lastDay = day
        mutableIsInFront.value = true
        count(UsageEvent.Opened(isNewOpen, isFreshStart))
        if (isFreshStart) mapLoad.time(isInFront)
    }

    fun onStop() {
        if (!isInFront.value) return
        leftAt = sinceBoot()
        mutableIsInFront.value = false
        count(UsageEvent.Left)
    }
}
