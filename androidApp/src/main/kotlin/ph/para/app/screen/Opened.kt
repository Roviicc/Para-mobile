package ph.para.app.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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

/** @property onFlip shows its routes the other way round. */
internal class OpenPlace(
    val hotspot: Hotspot,
    val card: HintuanCard,
    val onFlip: () -> Unit,
)

/**
 * What is open, found on the map there is.
 *
 * @property isMapHere whether there is a map to find it on.
 * @property direction the open route, on its full line once that is read. Null when none is open, or
 *   the map no longer has it.
 * @property listed the directions of the open list, or of the open place's routes, that the map has.
 * @property place the open place's card. Null when none is open, or the map no longer has it.
 */
internal data class Opened(
    val destination: Destination,
    val line: LineState,
    val isMapHere: Boolean,
    val direction: Direction?,
    val listed: List<Direction>,
    val place: OpenPlace?,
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
    var isFlipped by rememberSaveable(destination) { mutableStateOf(false) }
    val place =
        remember(destination, map, isFlipped) {
            val hotspotId = (destination as? Destination.Place)?.hotspotId
            map?.hotspots?.find { it.id == hotspotId }?.let { hotspot ->
                val card = hintuanCard(hotspot, map, isWholePlace = false, isFlipped)
                OpenPlace(hotspot, card, onFlip = { isFlipped = !card.isTheWayBack })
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
