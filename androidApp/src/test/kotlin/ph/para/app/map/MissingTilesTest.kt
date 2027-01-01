package ph.para.app.map

import org.maplibre.android.tile.TileOperation
import kotlin.test.Test
import kotlin.test.assertEquals

class MissingTilesTest {
    private val tiles = MissingTiles()

    private fun tell(
        operation: TileOperation,
        x: Int = 1,
    ) = tiles.onTileAction(operation, x, 2, 14, 0, 14, "streets")

    @Test
    fun aTileIsMissingFromItsErrorUntilItComes() {
        tell(TileOperation.RequestedFromNetwork)
        assertEquals(false, tiles.isAny)
        tell(TileOperation.Error)
        tell(TileOperation.EndParse, x = 9)
        tell(TileOperation.RequestedFromNetwork)
        assertEquals(true, tiles.isAny)
        tell(TileOperation.EndParse)
        assertEquals(false, tiles.isAny)
    }

    @Test
    fun oneNoLongerWantedIsNotMissed() {
        tell(TileOperation.Error)
        tell(TileOperation.Cancelled)
        assertEquals(false, tiles.isAny)
    }
}
