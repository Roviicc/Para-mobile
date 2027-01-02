package ph.para.shared.domain

import ph.para.shared.model.LngLat
import ph.para.shared.model.TileAddress
import ph.para.shared.model.WalkWay
import ph.para.shared.model.WayFacts
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.sinh
import kotlin.test.Test
import kotlin.test.assertEquals

/** The website's cases (walk-ways-around-test.mjs), and where a street's tile is worked out. */
class StreetTilesTest {
    private val start = LngLat(120.9905, 14.6085)
    private val end = LngLat(120.992, 14.6085)
    private val tile = TileAddress(14, 13698, 7519)

    private fun street(vararg points: LngLat) =
        WalkWay(listOf(points.toList()), WayFacts(wayClass = "minor"))

    /** A point by its steps on [tile]'s own grid, past its edge too. */
    private fun step(
        x: Int,
        y: Int,
    ): LngLat {
        val down = (tile.y + y / 4096.0) / (1 shl 14)
        return LngLat(
            lng = (tile.x + x / 4096.0) / (1 shl 14) * 360 - 180,
            lat = atan(sinh(PI - 2 * PI * down)) * 180 / PI,
        )
    }

    @Test
    fun theStreetsRoundTheWalkAreFoundEachWithItsTile() {
        val near = street(start, end)
        val far = street(LngLat(121.02, 14.62), LngLat(121.03, 14.62))
        assertEquals(listOf(near.copy(tile = tile)), streetsAround(start, end, listOf(near, far)))
    }

    @Test
    fun aStreetThatPassesThroughWithNoPointThereIsKept() {
        val across = street(LngLat(120.9855, 14.6087), LngLat(120.997, 14.6087))
        assertEquals(1, streetsAround(start, end, listOf(across)).size)
    }

    @Test
    fun aLineWithNoPointsTakesNothingFromTheRestOfItsStreet() {
        val street = street(start, end).let { it.copy(lines = it.lines + listOf(emptyList())) }
        assertEquals(listOf(street.copy(tile = tile)), streetsAround(start, end, listOf(street)))
    }

    @Test
    fun withTheTileOfEitherEndMissingThereAreNone() {
        val nextTileEast = LngLat(121.006, 14.6085)
        assertEquals(emptyList(), streetsAround(start, nextTileEast, listOf(street(start, end))))
        assertEquals(emptyList(), streetsAround(start, end, emptyList()))
    }

    @Test
    fun theTilesRoundAWalkAreThoseWithin200Metres() {
        assertEquals(setOf(tile), streetTilesRound(step(2000, 2000), step(2400, 2000)))
        // 100 steps are about 58 m, and so the corner is near.
        assertEquals(
            setOf(
                tile,
                tile.copy(x = tile.x + 1),
                tile.copy(y = tile.y + 1),
                tile.copy(x = tile.x + 1, y = tile.y + 1),
            ),
            streetTilesRound(step(3700, 3996), step(3996, 3996)),
        )
    }

    /** In both tiles whole, it is walked in each up to the edge, and once. */
    @Test
    fun aStreetWholeWhereTwoTilesOverlapIsInBoth() {
        val inBoth = street(step(4080, 100), step(4110, 100))
        val west = street(step(3000, 100), step(4000, 100))
        val east = street(step(4200, 100), step(5000, 100))
        val found =
            streetsAround(step(3900, 90), step(4300, 90), listOf(west, inBoth, east, inBoth))
        assertEquals(
            listOf(tile, tile.copy(x = tile.x + 1)),
            found.filter { it.lines == inBoth.lines }.map { it.tile },
        )
    }

    /** What the western tile cut at the end of its edge is that tile's alone. */
    @Test
    fun aStreetCutWhereATilesEdgeEndsIsFromThatTile() {
        val cut = street(step(4040, 100), step(4096 + 64, 100))
        val west = street(step(3000, 100), step(4000, 100))
        val east = street(step(4200, 100), step(5000, 100))
        val found = streetsAround(step(3900, 90), step(4300, 90), listOf(west, cut, east))
        assertEquals(
            listOf<TileAddress?>(tile),
            found.filter { it.lines == cut.lines }.map { it.tile },
        )
    }

    /** Its end is there by chance: whole in both tiles, it was cut by neither. */
    @Test
    fun aWholeStreetThatEndsJustThereIsNotLost() {
        val whole = street(step(4032, 100), step(4120, 100))
        val west = street(step(3000, 100), step(4000, 100))
        val east = street(step(4200, 100), step(5000, 100))

        fun tilesIn(
            end: LngLat,
            loaded: List<WalkWay>,
        ) = streetsAround(step(3900, 90), end, loaded)
            .filter { it.lines == whole.lines }
            .map { it.tile }
        assertEquals(
            listOf<TileAddress?>(tile, tile.copy(x = tile.x + 1)),
            tilesIn(step(4300, 90), listOf(west, whole, east, whole)),
        )
        // With the eastern tile not in, it can only be the western one's.
        assertEquals(
            listOf<TileAddress?>(tile),
            tilesIn(step(3950, 90), listOf(west, whole)),
        )
    }
}
