package ph.para.app

import ph.para.shared.model.Confidence
import ph.para.shared.model.Direction
import ph.para.shared.model.Line
import ph.para.shared.model.Route
import ph.para.shared.model.TransportMode

/** A direction for a test that cares only for its id and its line. */
internal fun direction(
    id: String,
    line: Line?,
) = Direction(
    id = id,
    routeId = "route",
    name = null,
    originTerminal = null,
    destinationTerminal = null,
    line = line,
    reversed = false,
    confidence = Confidence.Drawn,
    route =
        Route(
            id = "route",
            signboard = null,
            longName = null,
            mode = TransportMode.Jeepney,
            fareNote = null,
            headHotspotId = null,
            tailHotspotId = null,
            via = null,
            name = "Cubao – Pasig",
        ),
)
