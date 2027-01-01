package ph.para.shared.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import ph.para.shared.domain.DistanceFareRule
import ph.para.shared.domain.FareTables
import ph.para.shared.domain.StationFareTable
import ph.para.shared.domain.StationFares
import ph.para.shared.domain.StationPrices
import kotlin.time.Instant

/*
 * The fares file as it is written. Any part that can't be read refuses it whole: a rule left out
 * would let an older fare pass for today's.
 */

private const val SCHEMA = 1.0
private const val WHOLE_PERCENT = 100

/**
 * The fares, from their file's JSON.
 *
 * @throws RefusedFileException when it is for a newer app, or any of it can't be read.
 */
internal fun readFareFile(file: JsonObject): FareTables {
    checkShape(file["schema"]?.numberOrNull())
    return try {
        publishedJson.decodeFromJsonElement(FareFileRows.serializer(), file).toTables()
    } catch (error: IllegalArgumentException) {
        // A SerializationException is one too, and so is what a row's own `require` throws.
        throw UnreadableFileException("The fares can't be read: ${error.message}", error)
    }
}

private fun checkShape(shape: Double?) {
    if (shape != null && shape > SCHEMA) throw MapTooNewException()
    if (shape != SCHEMA) {
        throw UnreadableFileException("The fares have shape $shape, not this app's")
    }
}

private data class FareFile(
    private val free: Set<String>,
    private val byDistance: Map<String, List<DistanceFareRule>>,
    private val byStation: Map<String, StationFares>,
) : FareTables {
    override fun isFree(mode: String): Boolean = mode in free

    override fun stationFares(line: String): StationFares? = byStation[line]

    override fun distanceRules(mode: String): List<DistanceFareRule> = byDistance[mode].orEmpty()
}

@Serializable
private data class FareFileRows(
    val free: List<FreeRow>,
    @SerialName("by_distance") val byDistance: List<DistanceRow>,
    @SerialName("by_station") val byStation: List<StationRow>,
) {
    init {
        requireEachOnce(byDistance.map { it.mode })
        requireEachOnce(byStation.map { it.line })
    }

    fun toTables(): FareTables =
        FareFile(
            free = free.mapTo(mutableSetOf()) { it.mode },
            byDistance = byDistance.associate { row -> row.mode to row.rules.map { it.toRule() } },
            byStation = byStation.associate { it.line to it.toFares() },
        )
}

@Serializable
private data class FreeRow(
    val mode: String,
)

@Serializable
private data class DistanceRow(
    val mode: String,
    val rules: List<RuleRow>,
) {
    init {
        requireOldestFirst(rules.map { it.from })
    }
}

@Serializable
private data class RuleRow(
    val from: String,
    @Serializable(with = WholeNumber::class) val minimum: Int,
    @SerialName("minimum_km")
    @Serializable(with = WholeNumber::class)
    val minimumKm: Int,
    @SerialName("per_km")
    @Serializable(with = WholeNumber::class)
    val perKm: Int,
    @SerialName("discount_percent")
    @Serializable(with = WholeNumber::class)
    val discountPercent: Int,
    @SerialName("round_to")
    @Serializable(with = WholeNumber::class)
    val roundTo: Int,
    // Not shown, but a rule without one is not one the publish wrote.
    @Suppress("unused") val source: String,
) {
    init {
        require(minimum > 0 && roundTo > 0) { "A fare or its rounding is nought." }
        require(discountPercent <= WHOLE_PERCENT) { "A discount is more than the fare." }
    }

    fun toRule(): DistanceFareRule =
        DistanceFareRule(from, minimum, minimumKm, perKm, discountPercent, roundTo)
}

@Serializable
private data class StationRow(
    val line: String,
    val stations: List<List<String>>,
    val tables: List<TableRow>,
) {
    init {
        require(stations.all { it.isNotEmpty() }) { "A station has no name." }
        requireOldestFirst(tables.map { it.from })
        val grids = tables.flatMap { listOf(it.regular, it.discounted) }
        require(grids.all { it.isOfSize(stations.size) }) {
            "A table is not one row and one column for each station."
        }
    }

    fun toFares(): StationFares = StationFares(stations, tables.map { it.toTable() })
}

@Serializable
private data class TableRow(
    val from: String,
    // Not shown, but a table without one is not one the publish wrote.
    @Suppress("unused") val source: String,
    val regular: PricesRow,
    val discounted: PricesRow,
) {
    fun toTable(): StationFareTable =
        StationFareTable(from, regular.toPrices(), discounted.toPrices())
}

private typealias GridInFile = List<
    List<
        @Serializable(with = WholeNumber::class)
        Int?,
    >,
>

@Serializable
private data class PricesRow(
    val card: GridInFile,
    val ticket: GridInFile,
) {
    fun isOfSize(size: Int): Boolean =
        listOf(card, ticket).all { grid -> grid.size == size && grid.all { it.size == size } } &&
            card.flatten().zip(ticket.flatten()).all { (card, ticket) ->
                if (card == null || ticket == null) card == ticket else card <= ticket
            }

    fun toPrices(): StationPrices = StationPrices(card, ticket)
}

private fun requireEachOnce(names: List<String>) {
    require(names.toSet().size == names.size) { "A mode or a line is listed twice." }
}

private val DAY = Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}")

/** Each of them a day there is, and after the one before it. */
private fun requireOldestFirst(days: List<String>) {
    require(days.isNotEmpty()) { "There is no rule or table." }
    require(days.all { DAY.matches(it) && Instant.parseOrNull("${it}T00:00:00Z") != null }) {
        "A rule or a table starts on no day."
    }
    require(days.zipWithNext().all { (before, after) -> before < after }) {
        "The rules or tables are not oldest first."
    }
}
