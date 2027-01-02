package ph.para.app.map

import org.maplibre.android.tile.TileOperation
import ph.para.shared.model.TileAddress
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TilesOnTheirWayTest {
    private val tiles = TilesOnTheirWay()
    private val near = TileAddress(14, 13698, 7519)

    private fun tell(
        operation: TileOperation,
        tile: TileAddress = near,
        source: String = TILES,
        overscaledZ: Int = 14,
    ) = tiles.onTileAction(operation, tile.x, tile.y, tile.z, 0, overscaledZ, source)

    private val isWaitedFor: Boolean
        get() = tiles.isAnyOf(setOf(near, near.copy(x = near.x + 1)))

    @Test
    fun aTileIsWaitedForUntilItsStreetsAreRead() {
        assertFalse(isWaitedFor)
        listOf(
            TileOperation.RequestedFromCache,
            TileOperation.RequestedFromNetwork,
            TileOperation.LoadFromNetwork,
            TileOperation.StartParse,
        ).forEach {
            tell(it)
            assertTrue(isWaitedFor, "$it")
        }
        tell(TileOperation.EndParse)
        assertFalse(isWaitedFor)
    }

    @Test
    fun oneThatFailedOrIsNoLongerWantedIsNotWaitedFor() {
        for (end in listOf(TileOperation.Error, TileOperation.Cancelled)) {
            tell(TileOperation.RequestedFromNetwork)
            tell(end)
            assertFalse(isWaitedFor, "$end")
        }
    }

    /** The map asks for the tiles of a few zooms out too, and they may be long in coming. */
    @Test
    fun aTileElsewhereIsNoReasonToWait() {
        tell(TileOperation.RequestedFromNetwork, TileAddress(11, 1712, 939))
        tell(TileOperation.RequestedFromNetwork, near.copy(y = near.y + 3))
        tell(TileOperation.RequestedFromNetwork, source = ROUTES)
        assertFalse(isWaitedFor)
    }

    @Test
    fun oneThatCameForACloserZoomIsIn() {
        tell(TileOperation.RequestedFromNetwork, overscaledZ = 14)
        tell(TileOperation.RequestedFromNetwork, overscaledZ = 15)
        tell(TileOperation.EndParse, overscaledZ = 15)
        assertFalse(isWaitedFor)
    }
}
