package ph.para.app.published

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import ph.para.shared.data.FareSource
import ph.para.shared.domain.Fares

/** Holds what rides cost, for every card. */
class FaresViewModel(
    private val source: FareSource,
) : ViewModel() {
    private val mutableFares = MutableStateFlow<Fares?>(null)

    /** Null for the moment it takes to read the copy on the phone. */
    val fares: StateFlow<Fares?> = mutableFares.asStateFlow()

    private var asking: Job? = null

    /** Asks whether the fares changed, each time the app comes to the front, as the map does. */
    fun refresh() {
        if (asking?.isActive == true) return
        asking = viewModelScope.launch { source.fares().collect { mutableFares.value = it } }
    }
}
