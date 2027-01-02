package ph.para.shared.domain

import ph.para.shared.model.LngLat
import ph.para.shared.model.TileAddress
import ph.para.shared.model.WalkWay
import kotlin.math.PI
import kotlin.math.asinh
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.tan

/*
 * Which streets a walk is looked for along, of those the map has loaded (the website's
 * walk-ways-around.ts). MapLibre hands a phone's app a street without the tile it is from, which the
 * website is told. So the tile is worked out here, from where the street's points lie.
 */

/** Para's deepest tiles, and the only ones with every footway and alley. */
public const val STREET_ZOOM: Int = 14

private const val TILES_ACROSS = 1 shl STREET_ZOOM

/** A tile's grid, and how far past its own edge it holds a copy of its neighbour's streets. */
private const val TILE_STEPS = 4096
private const val EDGE_STEPS = 64

private const val WHOLE_TURN_DEG = 360.0
private const val HALF_TURN_DEG = 180.0

/**
 * The streets to look for a walk from `start` to `end` along: those round the two, each with its
 * tile. None unless the tile at either end is in, so that a walk is never found through a gap where
 * one is missing. It is the straight line then. It goes through every way there is, so call it off
 * the main thread.
 *
 * @param loaded every way of the map's loaded tiles of [STREET_ZOOM], with no tile of its own. Ways
 *   of other zooms must be left out first: here one can't be told from another.
 */
public fun streetsAround(
    start: LngLat,
    end: LngLat,
    loaded: List<WalkWay>,
): List<WalkWay> {
    val placed = loaded.filter { it.lines.isNotEmpty() }.map { it to tilesHolding(it) }
    val isIn = placed.mapNotNullTo(mutableSetOf()) { (_, tiles) -> tiles.singleOrNull() }
    if (tileAt(start) !in isIn || tileAt(end) !in isIn) return emptyList()
    val box = boundsOf(listOf(start, end)).paddedBy(STREETS_AROUND_M)
    return placed
        .filter { (way) -> way.lines.any { boundsOf(it).overlaps(box) } }
        .groupBy({ (way) -> way }, { (_, tiles) -> tiles.filter { it in isIn } })
        .flatMap { (way, copies) ->
            val tiles = copies.first()
            // Whole where tiles overlap, it is in each of them. There once, one of them cut it.
            val from = if (copies.size < tiles.size) tiles.filter { it.cuts(way) } else tiles
            from.ifEmpty { tiles }.map { way.copy(tile = it) }
        }
}

/** The tile of [STREET_ZOOM] that a point is in. */
private fun tileAt(point: LngLat): TileAddress =
    TileAddress(
        STREET_ZOOM,
        x = floor(columnOf(point)).toInt(),
        y = floor(rowOf(point)).toInt(),
    )

private fun columnOf(point: LngLat): Double =
    (point.lng + HALF_TURN_DEG) / WHOLE_TURN_DEG * TILES_ACROSS

private fun rowOf(point: LngLat): Double =
    (1 - asinh(tan(toRadians(point.lat))) / PI) / 2 * TILES_ACROSS

private fun columnsOf(way: WalkWay): List<Int> =
    way.lines.flatten().map { (columnOf(it) * TILE_STEPS).roundToInt() }

private fun rowsOf(way: WalkWay): List<Int> =
    way.lines.flatten().map { (rowOf(it) * TILE_STEPS).roundToInt() }

/** The first and the last step that a tile holds, its edges with it. */
private fun stepsOf(tile: Int): IntRange =
    tile * TILE_STEPS - EDGE_STEPS..(tile + 1) * TILE_STEPS + EDGE_STEPS

/** The tiles a way may have been read from: one, or each that holds all of it in its edge. */
private fun tilesHolding(way: WalkWay): List<TileAddress> {
    val rows = tilesHolding(rowsOf(way))
    return tilesHolding(columnsOf(way)).flatMap { x ->
        rows.map { y -> TileAddress(STREET_ZOOM, x, y) }
    }
}

/** The same along one side of the map. */
private fun tilesHolding(steps: List<Int>): List<Int> {
    val first = steps.minOrNull() ?: return emptyList()
    val last = steps.max()
    val middle = first.floorDiv(TILE_STEPS)
    return (middle - 1..middle + 1).filter { first in stepsOf(it) && last in stepsOf(it) }
}

/** Whether a way stops just where the tile's edge does. */
private fun TileAddress.cuts(way: WalkWay): Boolean {
    val (across, down) = stepsOf(x) to stepsOf(y)
    return columnsOf(way).any { it == across.first || it == across.last } ||
        rowsOf(way).any { it == down.first || it == down.last }
}
