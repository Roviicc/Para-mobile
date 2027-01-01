package ph.para.app.shell

import ph.para.shared.model.Direction
import ph.para.shared.model.Line

/** The full line of the open route. Its overview does until it is ready, and when it fails. */
sealed interface LineState {
    data object Loading : LineState

    /**
     * @property directionId whose line this is.
     * @property line null for a direction with no line.
     */
    data class Ready(
        val directionId: String,
        val line: Line?,
    ) : LineState

    data object Failed : LineState
}

/**
 * What to light for the open route: its full line, and its overview until there is one.
 *
 * @param direction null when the map no longer has it, or there is no map. Nothing is lit then.
 */
fun litLine(
    direction: Direction?,
    line: LineState,
): Line? {
    if (direction == null) return null
    val full = (line as? LineState.Ready)?.takeIf { it.directionId == direction.id }
    return full?.line ?: direction.line
}
