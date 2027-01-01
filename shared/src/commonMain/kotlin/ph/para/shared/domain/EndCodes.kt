package ph.para.shared.domain

import ph.para.shared.model.Direction

/** The sign code of the station a train leaves from. Null for any other ride. */
public fun startStationCode(direction: Direction): String? =
    railLineOf(direction)?.let { stationCode(it, directionEnds(direction).from) }

/** The sign code of the station a train goes to. Null for any other ride. */
public fun endStationCode(direction: Direction): String? =
    railLineOf(direction)?.let { stationCode(it, directionEnds(direction).to) }
