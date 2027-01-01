package ph.para.app.published

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ph.para.shared.data.FareSource
import ph.para.shared.domain.Fares
import ph.para.shared.domain.manilaDate
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes

private val LOOKS_AT_THE_DAY_EVERY = 1.minutes

/** The fares, and the day in Manila that rides are priced on. */
data class TodaysFares(
    val fares: Fares,
    val date: String,
)

/** Holds what rides cost today, for every card. */
class FaresViewModel(
    private val source: FareSource,
    private val clock: Clock,
) : ViewModel() {
    private val fares = MutableStateFlow<Fares?>(null)
    private val patient = PatientAsking(source::refusedFor)
    private var asking: Job? = null

    /**
     * Null for the moment it takes to read the copy on the phone. Another as Manila's day turns,
     * when a fare that was waiting for its date begins.
     */
    val today: StateFlow<TodaysFares?> =
        combine(fares.filterNotNull(), days(), ::TodaysFares)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), null)

    /** Asks whether the fares changed, each time the app comes to the front, as the map does. */
    fun refresh() {
        patient.isInFront.value = true
        if (asking?.isActive == true) return
        asking =
            viewModelScope.launch {
                patient.untilAnswered { source.fares().collect { fares.value = it } }
            }
    }

    /** The app is no longer in front. What was asked for still comes, and nothing more is asked. */
    fun leave() {
        patient.isInFront.value = false
    }

    private fun days(): Flow<String> =
        flow {
            while (true) {
                emit(manilaDate(clock.now()))
                delay(LOOKS_AT_THE_DAY_EVERY)
            }
        }.distinctUntilChanged()
}
