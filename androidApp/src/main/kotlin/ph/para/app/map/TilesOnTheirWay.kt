package ph.para.app.map

import org.maplibre.android.maps.MapView
import org.maplibre.android.tile.TileOperation
import ph.para.shared.model.TileAddress
import java.util.concurrent.ConcurrentHashMap

/**
 * The basemap's tiles that were asked for, and have neither come nor failed yet.
 *
 * The library calls a frame whole only once every tile is in, those with it that it keeps for a map
 * that is zoomed out later. On a slow line that may be long after the streets in sight.
 */
internal class TilesOnTheirWay : MapView.OnTileActionListener {
    // The library may tell of tiles on threads of its own.
    private val waitedFor = ConcurrentHashMap.newKeySet<TileAddress>()

    fun isAnyOf(tiles: Set<TileAddress>): Boolean = tiles.any(waitedFor::contains)

    override fun onTileAction(
        operation: TileOperation?,
        x: Int,
        y: Int,
        z: Int,
        wrap: Int,
        overscaledZ: Int,
        sourceID: String?,
    ) {
        if (sourceID != TILES) return
        // Not by how close it is drawn: one that came for another zoom has the same streets in it.
        val tile = TileAddress(z, x, y)
        when (operation) {
            TileOperation.RequestedFromCache,
            TileOperation.RequestedFromNetwork,
            TileOperation.StartParse,
            -> {
                waitedFor += tile
            }

            TileOperation.EndParse, TileOperation.Error, TileOperation.Cancelled -> {
                waitedFor -=
                    tile
            }

            else -> {
                Unit
            }
        }
    }
}
