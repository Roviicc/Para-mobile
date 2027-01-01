package ph.para.app.filter

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import ph.para.shared.domain.ModePick

private const val PICKS = "picks"

/** Holds which kinds of ride are shown. None picked shows every one. */
class FilterViewModel(
    private val savedState: SavedStateHandle,
) : ViewModel() {
    private val names = savedState.getStateFlow(PICKS, arrayListOf<String>())

    val picks: StateFlow<Set<ModePick>> =
        names.map(::picksOf).stateIn(viewModelScope, SharingStarted.Eagerly, picksOf(names.value))

    fun pick(picks: Set<ModePick>) {
        savedState[PICKS] = picks.mapTo(arrayListOf()) { it.name }
    }

    private fun picksOf(names: List<String>): Set<ModePick> =
        ModePick.entries.filterTo(mutableSetOf()) { it.name in names }
}
