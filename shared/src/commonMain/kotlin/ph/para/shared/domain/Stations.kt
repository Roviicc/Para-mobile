package ph.para.shared.domain

import ph.para.shared.model.Bound
import ph.para.shared.model.Direction
import ph.para.shared.model.RailLine
import ph.para.shared.model.TransportMode

/** A station by the name the map gives it, then the other names it goes by. */
private typealias StationNames = List<String>

private fun station(vararg names: String): StationNames = names.asList()

/** Dr. Santos to Fernando Poe Jr., in the order of LRMC's fare matrix: south to north. */
private val LRT1_STATIONS =
    listOf(
        station("Dr. Santos"),
        station("Ninoy Aquino Avenue"),
        station("PITX"),
        station("MIA Road"),
        station("Redemptorist-Aseana"),
        station("Baclaran"),
        station("EDSA"),
        station("Libertad"),
        station("Gil Puyat"),
        station("Vito Cruz"),
        station("Quirino"),
        station("Pedro Gil"),
        station("United Nations", "UN Avenue"),
        station("Central Terminal", "Central"),
        station("Carriedo"),
        station("Doroteo Jose", "D. Jose"),
        station("Bambang"),
        station("Tayuman"),
        station("Blumentritt"),
        station("Abad Santos"),
        station("R. Papa"),
        station("5th Avenue"),
        station("Monumento", "Yamaha Monumento"),
        station("Balintawak"),
        station("Fernando Poe Jr.", "Roosevelt"),
    )

/** Recto to Antipolo, in the order of LRTA's fare matrix: west to east. */
private val LRT2_STATIONS =
    listOf(
        station("Recto"),
        station("Legarda"),
        station("Pureza"),
        station("V. Mapa"),
        station("J. Ruiz"),
        station("Gilmore"),
        station("Betty Go - Belmonte"),
        station("Cubao", "Araneta Center - Cubao"),
        station("Anonas"),
        station("Katipunan"),
        station("Santolan"),
        station("Marikina-Pasig"),
        station("Antipolo"),
    )

/** North Avenue to Taft Avenue: north to south. */
private val MRT3_STATIONS =
    listOf(
        station("North Avenue"),
        station("Quezon Avenue"),
        station("Kamuning", "GMA Kamuning"),
        station("Cubao", "Araneta Center-Cubao"),
        station("Santolan-Annapolis"),
        station("Ortigas"),
        station("Shaw Boulevard"),
        station("Boni"),
        station("Guadalupe"),
        station("Buendia"),
        station("Ayala"),
        station("Magallanes"),
        station("Taft Avenue"),
    )

/**
 * The EDSA Carousel's stations, north to south, by the name riders and its signs use, then the
 * others. A station served one way only keeps its place. Ayala Malls Manila Bay, southbound, and
 * City of Dreams, northbound, share one.
 */
private val CAROUSEL_STATIONS =
    listOf(
        station("Monumento", "MCU"),
        station("Bagong Barrio"),
        station("Balintawak"),
        station("Kaingin"),
        station("Fernando Poe Jr.", "Roosevelt"),
        station("SM North EDSA", "SM North"),
        station("North Avenue", "North Ave"),
        station("Philam", "Philam QC"),
        station("Quezon Avenue", "Quezon Ave"),
        station("Kamuning", "GMA Kamuning"),
        station("Nepa Q-Mart"),
        station("Main Avenue", "Main Ave"),
        station("Santolan-Annapolis", "Santolan"),
        station("Ortigas"),
        station("Guadalupe"),
        station("Buendia"),
        station("Ayala", "One Ayala"),
        station("Tramo"),
        station("Taft Avenue", "Taft"),
        station("Roxas Boulevard", "Roxas Blvd"),
        station("SM Mall of Asia", "MOA"),
        station("DFA"),
        station("Ayala Malls Manila Bay", "City of Dreams"),
        station("PITX"),
    )

private fun stationsOf(line: RailLine): List<StationNames> =
    when (line) {
        RailLine.Lrt1 -> LRT1_STATIONS
        RailLine.Lrt2 -> LRT2_STATIONS
        RailLine.Mrt3 -> MRT3_STATIONS
    }

/** Case, spaces and punctuation aside: "Betty Go - Belmonte" is "Betty Go-Belmonte". */
internal fun stationKey(name: String): String =
    name.lowercase().filter { it in 'a'..'z' || it in '0'..'9' }

/** Where a station sits in its line's list, by any of its names, or null when it is not on it. */
internal fun stationIndex(
    line: RailLine,
    name: String,
): Int? {
    val key = stationKey(name)
    return stationsOf(line).indexOfFirst { names -> names.any { stationKey(it) == key } }.orNull()
}

private fun carouselStationIndex(name: String): Int? {
    val key = name.trim().lowercase()
    return CAROUSEL_STATIONS.indexOfFirst { names -> names.any { it.lowercase() == key } }.orNull()
}

private fun Int.orNull(): Int? = takeIf { it >= 0 }

/** Dr. Santos's number. LRT-1's codes count down from its south end as the list counts up. */
private const val LRT1_SOUTH_END = 26

/** A station's place on its line, counted from the north or west end. */
private fun stationNumber(
    line: RailLine,
    name: String,
): Int? =
    stationIndex(line, name)?.let { index ->
        if (line == RailLine.Lrt1) LRT1_SOUTH_END - index else index + 1
    }

/**
 * The code a station's signs carry, `YL02`, by any of its names. Null when the line has no such
 * station. GL is the Green Line, LRT-1. PL is the Purple Line, LRT-2. YL is the Yellow, MRT-3.
 */
public fun stationCode(
    line: RailLine,
    name: String,
): String? {
    val number = stationNumber(line, name) ?: return null
    val prefix =
        when (line) {
            RailLine.Lrt1 -> "GL"
            RailLine.Lrt2 -> "PL"
            RailLine.Mrt3 -> "YL"
        }
    return prefix + number.toString().padStart(2, '0')
}

/**
 * A train's or the EDSA Carousel's bound, from its two ends' places on the line. Null for any other
 * direction, or when the line does not know an end: never a guess.
 */
public fun railBound(direction: Direction): Bound? {
    val ends = directionEnds(direction)
    val line = railLineOf(direction)
    return when {
        direction.route.mode == TransportMode.Busway -> {
            boundBetween(
                carouselStationIndex(ends.from),
                carouselStationIndex(ends.to),
                towardLower = Bound.Northbound,
                towardHigher = Bound.Southbound,
            )
        }

        line != null -> {
            val isEastWest = line == RailLine.Lrt2
            boundBetween(
                stationNumber(line, ends.from),
                stationNumber(line, ends.to),
                towardLower = if (isEastWest) Bound.Westbound else Bound.Northbound,
                towardHigher = if (isEastWest) Bound.Eastbound else Bound.Southbound,
            )
        }

        else -> {
            null
        }
    }
}

private fun boundBetween(
    start: Int?,
    end: Int?,
    towardLower: Bound,
    towardHigher: Bound,
): Bound? =
    when {
        start == null || end == null || start == end -> null
        end > start -> towardHigher
        else -> towardLower
    }
