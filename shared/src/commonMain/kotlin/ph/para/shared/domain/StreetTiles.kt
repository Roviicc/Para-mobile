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
    val placed = loaded.map(::PlacedWay)
    val isIn = placed.mapNotNullTo(mutableSetOf()) { it.tiles.singleOrNull() }
    if (tileAt(start) !in isIn || tileAt(end) !in isIn) return emptyList()
    val box = boundsOf(listOf(start, end)).paddedBy(STREETS_AROUND_M)
    return placed
        .filter { it.reaches(box) }
        .groupBy { it.way }
        .flatMap { (way, copies) ->
            val placedWay = copies.first()
            val tiles = placedWay.tiles.filter { it in isIn }
            // Whole where tiles overlap, it is in each of them. There once, one of them cut it.
            val from = if (copies.size < tiles.size) tiles.filter(placedWay::isCutBy) else tiles
            from.ifEmpty { tiles }.map { way.copy(tile = it) }
        }
}

/** The tiles of [STREET_ZOOM] round a walk, whether the map has them or not. */
public fun streetTilesRound(
    start: LngLat,
    end: LngLat,
): Set<TileAddress> {
    val box = boundsOf(listOf(start, end)).paddedBy(STREETS_AROUND_M)
    val first = tileAt(LngLat(box.west, box.north))
    val last = tileAt(LngLat(box.east, box.south))
    return (first.x..last.x).flatMapTo(mutableSetOf()) { x ->
        (first.y..last.y).map { y -> TileAddress(STREET_ZOOM, x, y) }
    }
}

/** The tile of [STREET_ZOOM] that a point is in. */
private fun tileAt(point: LngLat): TileAddress =
    TileAddress(
        STREET_ZOOM,
        x = floor(columnOf(point.lng)).toInt(),
        y = floor(rowOf(point.lat)).toInt(),
    )

private fun columnOf(lng: Double): Double = (lng + HALF_TURN_DEG) / WHOLE_TURN_DEG * TILES_ACROSS

private fun rowOf(lat: Double): Double = (1 - asinh(tan(toRadians(lat))) / PI) / 2 * TILES_ACROSS

/** The first and the last step that a tile holds, its edges with it. */
private fun stepsOf(tile: Int): IntRange =
    tile * TILE_STEPS - EDGE_STEPS..(tile + 1) * TILE_STEPS + EDGE_STEPS

/** A way, and how far it reaches on the tiles' grid. */
private class PlacedWay(
    val way: WalkWay,
) {
    private val reach = way.lines.filter { it.isNotEmpty() }.map(::boundsOf)
    private val columns = reach.flatMap { listOf(it.west, it.east) }.stepsBy(::columnOf)
    private val rows = reach.flatMap { listOf(it.north, it.south) }.stepsBy(::rowOf)

    /** The tiles it may have been read from: one, or each that holds all of it in its edge. */
    val tiles: List<TileAddress> =
        tilesHolding(columns).flatMap { x ->
            tilesHolding(rows).map { y -> TileAddress(STREET_ZOOM, x, y) }
        }

    fun reaches(box: Bounds): Boolean = reach.any(box::overlaps)

    /** Whether it stops just where the tile's edge does. */
    fun isCutBy(tile: TileAddress): Boolean =
        columns?.touchesTheEndOf(stepsOf(tile.x)) == true ||
            rows?.touchesTheEndOf(stepsOf(tile.y)) == true
}

/** From the first step to the last. Null where there is no point. */
private fun List<Double>.stepsBy(place: (Double) -> Double): IntRange? {
    val (first, last) = (minOrNull() ?: return null) to max()
    if (!first.isFinite() || !last.isFinite()) return null
    val steps = listOf(first, last).map { (place(it) * TILE_STEPS).roundToInt() }
    return steps.min()..steps.max()
}

private fun IntRange.touchesTheEndOf(tile: IntRange): Boolean =
    first == tile.first || last == tile.last

private fun tilesHolding(steps: IntRange?): List<Int> {
    if (steps == null) return emptyList()
    val middle = steps.first.floorDiv(TILE_STEPS)
    return (middle - 1..middle + 1).filter { tile ->
        stepsOf(tile).let { steps.first in it && steps.last in it }
    }
}
