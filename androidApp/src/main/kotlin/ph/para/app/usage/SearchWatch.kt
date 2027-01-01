package ph.para.app.usage

import ph.para.shared.model.SearchOutcome
import ph.para.shared.model.UsageEvent
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** Words left alone for so long are what the commuter meant to look for. */
internal val RESTED_AFTER: Duration = 1.seconds

private const val LEAST_LETTERS = 2

/** Whether enough is typed to be a search. A route's number is letters enough. */
internal fun isSearchable(typed: String): Boolean =
    typed.count { it.isLetterOrDigit() } >= LEAST_LETTERS

/** Tells how each opening of the search field went. It is never handed the words. */
class SearchWatch(
    private val count: (UsageEvent) -> Unit,
) {
    private var hasRested = false
    private var hasPicked = false

    /** The field was opened or closed. */
    fun onOpenOrClose() {
        hasRested = false
        hasPicked = false
        count(UsageEvent.SearchEnded)
    }

    /** Words rested in the field, and this is whether anything was listed for them. */
    fun onRest(isFound: Boolean) {
        hasRested = true
        val outcome =
            when {
                hasPicked -> SearchOutcome.Picked
                isFound -> SearchOutcome.Found
                else -> SearchOutcome.Nothing
            }
        count(UsageEvent.Searched(outcome))
    }

    /** A result was opened. One picked before the words rested counts once they have. */
    fun onPick() {
        hasPicked = true
        if (hasRested) count(UsageEvent.Searched(SearchOutcome.Picked))
    }
}
