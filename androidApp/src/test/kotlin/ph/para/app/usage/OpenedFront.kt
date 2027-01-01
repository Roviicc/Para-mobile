package ph.para.app.usage

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import ph.para.shared.model.ManilaDay
import ph.para.shared.model.UsageEvent
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/** The test's own clock, as if the phone had just been turned on. */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun TestScope.sinceStart(): () -> Duration = { currentTime.milliseconds }

/** An app that has just been opened. */
internal fun TestScope.openedFront(
    scope: CoroutineScope,
    events: MutableList<UsageEvent>,
): AppFront {
    val mapLoad = MapLoadWatch(events::add, scope, startedAt = Duration.ZERO, sinceStart())
    return AppFront(events::add, mapLoad, sinceStart(), today = { ManilaDay("2027-02-01") })
        .apply { onStart(leftBefore = null) }
}
