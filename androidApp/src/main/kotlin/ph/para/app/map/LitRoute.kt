package ph.para.app.map

import ph.para.shared.domain.lineAsRidden
import ph.para.shared.domain.liveryOf
import ph.para.shared.domain.passStretches
import ph.para.shared.model.Direction
import ph.para.shared.model.Hotspot
import ph.para.shared.model.LngLat

/**
 * A direction drawn over the rest.
 *
 * @property line its line, in the order it is ridden.
 * @property pass the stretches where it passes its hintuans, drawn green up close.
 */
internal data class LitRoute(
    val line: List<LngLat>,
    val pass: List<List<LngLat>>,
    val look: LineLook,
)

/** It walks the line past every box near it, so work it out off the main thread. */
internal fun litRoute(
    direction: Direction,
    hotspots: List<Hotspot>,
    look: LineLook = lineLookOf(liveryOf(direction)),
): LitRoute =
    LitRoute(
        line = lineAsRidden(direction, hotspots),
        pass = passStretches(direction, hotspots),
        look = look,
    )
