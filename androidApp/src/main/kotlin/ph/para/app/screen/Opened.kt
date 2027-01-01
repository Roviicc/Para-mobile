package ph.para.app.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ph.para.app.shell.Destination
import ph.para.app.shell.LineState
import ph.para.app.shell.ShellViewModel
import ph.para.app.shell.onFullLine
import ph.para.shared.model.Direction
import ph.para.shared.model.PublishedMap

/**
 * What is open, found on the map there is.
 *
 * @property isMapHere whether there is a map to find it on.
 * @property direction the open route, on its full line once that is read. Null when none is open, or
 *   the map no longer has it.
 * @property listed the directions of the open list that the map still has, in its order.
 */
internal data class Opened(
    val destination: Destination,
    val line: LineState,
    val isMapHere: Boolean,
    val direction: Direction?,
    val listed: List<Direction>,
) {
    val isAnything: Boolean
        get() = destination != Destination.Routes

    val isListGone: Boolean
        get() = isMapHere && listed.isEmpty()
}

@Composable
internal fun rememberOpened(
    shell: ShellViewModel,
    map: PublishedMap?,
): Opened {
    val destination by shell.destination.collectAsStateWithLifecycle()
    val line by shell.line.collectAsStateWithLifecycle()
    return remember(destination, line, map) {
        val directions = map?.directions.orEmpty()
        val routeId = (destination as? Destination.Route)?.directionId
        val listedIds = (destination as? Destination.RoutesHere)?.directionIds.orEmpty()
        Opened(
            destination = destination,
            line = line,
            isMapHere = map != null,
            direction = onFullLine(directions.find { it.id == routeId }, line),
            listed = directions.filter { it.id in listedIds },
        )
    }
}
