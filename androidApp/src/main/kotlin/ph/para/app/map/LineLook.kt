package ph.para.app.map

import androidx.compose.ui.graphics.Color
import ph.para.app.design.ParaColors
import ph.para.shared.model.Livery

/** A lit line's colours: the line itself, and the chevrons that say which way it runs. */
internal data class LineLook(
    val line: Color,
    val arrow: Color,
)

/** What a list's lines wear while none of them is picked. */
internal val ListedLook = light(ParaColors.mapRouteLineSurfaceSelected)

/** A picked card's line wears the card's colour, and the chevrons its words' light or dark. */
internal fun lineLookOf(livery: Livery): LineLook =
    when (livery) {
        Livery.Jeep -> light(ParaColors.cardJeepSurface)
        Livery.UvExpress -> dark(ParaColors.cardUvExpressSurfaceBorder)
        Livery.EJeep -> dark(ParaColors.cardEjeepSurfaceBorder)
        Livery.Bus -> light(ParaColors.cardBusSurface)
        Livery.LightRailWayOne -> light(ParaColors.mapRailLightRailWayOneSurface)
        Livery.LightRailWayTwo -> light(ParaColors.mapRailLightRailWayTwoSurface)
        Livery.MetroRailWayThree -> dark(ParaColors.mapRailMetroRailWayThreeSurface)
        Livery.Ferry -> light(ParaColors.mapFerrySurface)
        Livery.EdsaCarousel -> light(ParaColors.cardRedSurface)
    }

private fun light(line: Color) = LineLook(line, arrow = ParaColors.mapRouteLineArrowRest)

private fun dark(line: Color) = LineLook(line, arrow = ParaColors.mapRouteLineArrowInverse)
