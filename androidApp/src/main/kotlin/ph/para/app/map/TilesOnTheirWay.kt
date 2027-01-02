package ph.para.app.map

import org.maplibre.android.maps.MapView
import org.maplibre.android.tile.TileOperation
import ph.para.shared.model.TileAddress
import java.util.concurrent.ConcurrentHashMap

/**
 * The basemap's tiles that the map is waiting for: made, and neither read nor failed yet.
 *
 * The library calls a frame whole only once every tile is in, those with it that it keeps for a map
 * that is zoomed out later. On a slow line that may be long after the streets in sight.
 *
 * Have it told of tiles from before the map has a style, or it misses the first.
 */
internal class TilesOnTheirWay : MapView.OnTileActionListener {
    /** The map may hold one tile for two zooms at once, and let go of only one of them. */
    private data class Drawn(
        val tile: TileAddress,
        val forZoom: Int,
    )

    // The library may tell of tiles on threads of its own.
    private val waitedFor = ConcurrentHashMap.newKeySet<Drawn>()

    fun isAnyOf(tiles: Set<TileAddress>): Boolean = waitedFor.any { it.tile in tiles }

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
        val drawn = Drawn(TileAddress(z, x, y), overscaledZ)
        when (operation) {
            // As a tile is made too, before it is asked for. A request says less: one that is in is
            // asked for again, to keep it fresh, and nothing is told when it had not changed.
            TileOperation.StartParse -> {
                waitedFor += drawn
            }

            TileOperation.EndParse, TileOperation.Error, TileOperation.Cancelled -> {
                waitedFor -= drawn
            }

            else -> {
                return
            }
        }
    }
}
