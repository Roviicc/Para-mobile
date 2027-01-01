package ph.para.app.usage

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import ph.para.shared.data.UsageCounter

/**
 * The commuter's choice to share the usage counts, or not.
 *
 * @param scope for as long as the app runs, so that a turn is seen through with the settings closed.
 */
class UsageSwitch(
    private val counter: UsageCounter,
    private val notes: SendsNotes,
    private val scope: CoroutineScope,
) {
    /** Null until what the phone keeps has been read. */
    val isOn: StateFlow<Boolean?> = counter.isOn

    fun turn(isOn: Boolean) {
        scope.launch {
            counter.turn(isOn)
            notes.plan()
        }
    }
}
