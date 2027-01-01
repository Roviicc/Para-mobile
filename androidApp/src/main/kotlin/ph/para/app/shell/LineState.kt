package ph.para.app.shell

import ph.para.shared.model.Line

/** The full line of the open route. Its overview does until it is ready, and when it fails. */
sealed interface LineState {
    data object Loading : LineState

    /** @property line null for a direction with no line. */
    data class Ready(
        val line: Line?,
    ) : LineState

    data object Failed : LineState
}
