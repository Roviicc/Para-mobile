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
    fun aTileIsWaitedForFromWhenItIsMadeUntilItIsRead() {
        assertFalse(isWaitedFor)
        listOf(
            TileOperation.StartParse,
            TileOperation.RequestedFromCache,
            TileOperation.RequestedFromNetwork,
            TileOperation.LoadFromNetwork,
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
            tell(TileOperation.StartParse)
            tell(end)
            assertFalse(isWaitedFor, "$end")
        }
    }

    /** The map asks for the tiles of a few zooms out too, and they may be long in coming. */
    @Test
    fun aTileElsewhereIsNoReasonToWait() {
        tell(TileOperation.StartParse, TileAddress(11, 1712, 939))
        tell(TileOperation.StartParse, near.copy(y = near.y + 3))
        tell(TileOperation.StartParse, source = ROUTES)
        assertFalse(isWaitedFor)
    }

    /** As the map zooms out, it holds the same tile for both zooms, and lets go of the closer. */
    @Test
    fun oneLetGoForAnotherZoomIsStillWaitedFor() {
        tell(TileOperation.StartParse, overscaledZ = 15)
        tell(TileOperation.StartParse, overscaledZ = 14)
        tell(TileOperation.Cancelled, overscaledZ = 15)
        assertTrue(isWaitedFor)
        tell(TileOperation.EndParse, overscaledZ = 14)
        assertFalse(isWaitedFor)
    }

    /** One that is in is asked for again to keep it fresh, and nobody is told that it had not changed. */
    @Test
    fun oneThatIsInAndAskedForAgainIsNotWaitedFor() {
        tell(TileOperation.StartParse)
        tell(TileOperation.EndParse)
        tell(TileOperation.RequestedFromNetwork)
        assertFalse(isWaitedFor)
    }
}
