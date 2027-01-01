package ph.para.app.shell

import ph.para.shared.domain.withLineFile
import ph.para.shared.model.Direction
import ph.para.shared.model.LineFile

/** The full line of the open route. Its overview does until it is ready, and when it fails. */
sealed interface LineState {
    data object Loading : LineState

    /**
     * @property directionId whose line this is.
     * @property file its line is null for a direction with no line.
     */
    data class Ready(
        val directionId: String,
        val file: LineFile,
    ) : LineState

    data object Failed : LineState
}

/**
 * The open direction on its full line, and on its overview until there is one.
 *
 * @param direction null when the map no longer has it, or there is no map.
 */
fun onFullLine(
    direction: Direction?,
    line: LineState,
): Direction? {
    val full = (line as? LineState.Ready)?.takeIf { it.directionId == direction?.id }
    return if (direction == null || full == null) direction else withLineFile(direction, full.file)
}
