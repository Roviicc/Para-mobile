package ph.para.app.map

import org.maplibre.android.maps.MapView
import org.maplibre.android.tile.TileOperation
import java.util.concurrent.ConcurrentHashMap

/**
 * The tiles that failed and have not come since. The library calls a frame whole with them left out,
 * as it waits for nothing more.
 */
internal class MissingTiles : MapView.OnTileActionListener {
    private data class Tile(
        val x: Int,
        val y: Int,
        val zoom: Int,
        val source: String?,
    )

    // The library may tell of tiles on threads of its own.
    private val missing = ConcurrentHashMap.newKeySet<Tile>()

    val isAny: Boolean get() = missing.isNotEmpty()

    override fun onTileAction(
        operation: TileOperation?,
        x: Int,
        y: Int,
        z: Int,
        wrap: Int,
        overscaledZ: Int,
        sourceID: String?,
    ) {
        val tile = Tile(x, y, z, sourceID)
        when (operation) {
            TileOperation.Error -> missing += tile

            // It came after all, or is no longer in sight.
            TileOperation.EndParse, TileOperation.Cancelled -> missing -= tile

            else -> Unit
        }
    }
}
