package ph.para.app.usage

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import ph.para.shared.domain.LONGEST_MAP_LOAD
import ph.para.shared.domain.mapLoadLeftAfter
import ph.para.shared.domain.mapLoadOf
import ph.para.shared.model.MapLoad
import ph.para.shared.model.UsageEvent
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** An app Android had started longer ago was started for background work, and not for the commuter. */
private val STARTED_TO_BE_SEEN = 5.seconds

/**
 * Times the map from the app's start until the streets and the routes are both drawn.
 *
 * @param startedAt when Android started the app, by [sinceBoot].
 */
class MapLoadWatch(
    private val count: (UsageEvent) -> Unit,
    private val scope: CoroutineScope,
    private val startedAt: Duration,
    private val sinceBoot: () -> Duration,
) {
    private val isDrawn = MutableStateFlow(false)

    fun onDrawn() {
        isDrawn.value = true
    }

    fun time(isInFront: StateFlow<Boolean>) {
        val now = sinceBoot()
        val from = startedAt.takeIf { now - it < STARTED_TO_BE_SEEN } ?: now
        scope.launch { count(UsageEvent.MapTimed(loadFrom(from, isInFront))) }
    }

    private suspend fun loadFrom(
        from: Duration,
        isInFront: StateFlow<Boolean>,
    ): MapLoad? {
        val wasDrawn =
            withTimeoutOrNull(LONGEST_MAP_LOAD - (sinceBoot() - from)) {
                val isOver = combine(isDrawn, isInFront) { drawn, inFront -> drawn || !inFront }
                isOver.first { it }
                isDrawn.value
            }
        val waited = sinceBoot() - from
        return when (wasDrawn) {
            null -> MapLoad.NotDrawn
            true -> mapLoadOf(waited)
            false -> mapLoadLeftAfter(waited)
        }
    }
}
