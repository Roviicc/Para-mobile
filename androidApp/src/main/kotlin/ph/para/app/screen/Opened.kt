package ph.para.app.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ph.para.app.shell.Destination
import ph.para.app.shell.LineState
import ph.para.app.shell.ShellViewModel
import ph.para.app.shell.onFullLine
import ph.para.shared.domain.HintuanCard
import ph.para.shared.domain.hintuanCard
import ph.para.shared.model.Direction
import ph.para.shared.model.Hotspot
import ph.para.shared.model.PublishedMap

/** @property isFlipped whether the other way round was asked for, which another box keeps. */
internal class OpenPlace(
    val hotspot: Hotspot,
    val card: HintuanCard,
    val isFlipped: Boolean,
)

/**
 * What is open, found on the map there is.
 *
 * @property isMapHere whether there is a map to find it on.
 * @property direction the open route, on its full line once that is read. Null when none is open, or
 *   the map no longer has it.
 * @property listed the directions of the open list, or of the open place's routes, that the map has.
 * @property level how many things were opened one over another to come to it.
 * @property place the open place's card. Null when none is open, or the map no longer has it.
 */
internal data class Opened(
    val destination: Destination,
    val line: LineState,
    val isMapHere: Boolean,
    val direction: Direction?,
    val listed: List<Direction>,
    val place: OpenPlace?,
    val level: Int = 0,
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
    val opened by shell.opened.collectAsStateWithLifecycle()
    val line by shell.line.collectAsStateWithLifecycle()
    val destination = opened.lastOrNull() ?: Destination.Routes
    return rememberOpened(destination, line, map).copy(level = opened.size)
}

@Composable
private fun rememberOpened(
    destination: Destination,
    line: LineState,
    map: PublishedMap?,
): Opened {
    val place =
        remember(destination, map) {
            val open = destination as? Destination.Place
            map?.hotspots?.find { it.id == open?.hotspotId }?.let { hotspot ->
                val isFlipped = open?.isFlipped == true
                val card = hintuanCard(hotspot, map, isWholePlace = false, isFlipped)
                OpenPlace(hotspot, card, isFlipped)
            }
        }
    return remember(destination, line, map, place) {
        val directions = map?.directions.orEmpty()
        val routeId = (destination as? Destination.Route)?.directionId
        val listedIds = (destination as? Destination.RoutesHere)?.directionIds.orEmpty()
        Opened(
            destination = destination,
            line = line,
            isMapHere = map != null,
            direction = onFullLine(directions.find { it.id == routeId }, line),
            listed =
                place?.card?.cards?.flatMap { card -> card.rows.map { it.direction } }
                    ?: directions.filter { it.id in listedIds },
            place = place,
        )
    }
}

/** What Back would show. Its line is not read, as it is not on the map. */
@Composable
internal fun rememberBehind(
    shell: ShellViewModel,
    map: PublishedMap?,
): Opened {
    val behind by shell.behind.collectAsStateWithLifecycle()
    return rememberOpened(behind ?: Destination.Routes, LineState.Loading, map)
}
