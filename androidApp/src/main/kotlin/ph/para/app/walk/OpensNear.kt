package ph.para.app.walk

import ph.para.app.map.MapCameraViewModel
import ph.para.app.near.NearRoutes
import ph.para.shared.domain.NearWay
import ph.para.shared.model.PublishedMap

/** What a tap on a route near does besides opening it: the map goes to the walk, which is drawn. */
internal fun opensNear(
    near: NearRoutes,
    map: PublishedMap?,
    mapCamera: MapCameraViewModel,
    walks: WalkViewModel,
): (NearWay) -> Unit =
    { way ->
        mapCamera.openNear(near, way, map?.hotspots.orEmpty())
        near.at?.let { walks.open(it, way) }
    }
