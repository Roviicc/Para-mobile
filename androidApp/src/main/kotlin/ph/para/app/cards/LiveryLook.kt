package ph.para.app.cards

import androidx.compose.ui.graphics.Color
import ph.para.app.design.ParaColors
import ph.para.app.design.ParaShadows
import ph.para.app.design.ShadowLayer
import ph.para.shared.model.Livery

/** A card's fill, a row's of it under a finger, and what is written on both. */
internal class CardFill(
    val rest: Color,
    val pressed: Color,
    val ink: Color,
)

internal class BadgeLook(
    val fill: Color,
    val ink: Color,
)

/**
 * A livery's colours on a list of routes, as the website has them.
 *
 * @property near the card of a route near.
 * @property list the card of a place's routes.
 */
internal class LiveryLook(
    val near: CardFill,
    val list: CardFill,
    val badge: BadgeLook,
    val shadows: List<ShadowLayer> = ParaShadows.routeCardFill,
)

private val jeep =
    LiveryLook(
        near =
            CardFill(
                ParaColors.commuterModeJeep,
                ParaColors.commuterModeJeepLine,
                ParaColors.commuterModeOnJeep,
            ),
        list =
            CardFill(
                ParaColors.cardJeepFill,
                ParaColors.cardJeepSurfaceSecondary,
                ParaColors.textOnFill,
            ),
        badge = BadgeLook(ParaColors.cardBusOnSurface, ParaColors.cardJeepSurface),
    )
private val uvExpress =
    LiveryLook(
        near =
            CardFill(
                ParaColors.commuterModeUv,
                ParaColors.commuterModeUvLine,
                ParaColors.commuterModeOnUv,
            ),
        list =
            CardFill(
                ParaColors.cardUvExpressFill,
                ParaColors.cardUvExpressSurfaceSecondary,
                ParaColors.textPrimary,
            ),
        badge = BadgeLook(ParaColors.surfaceInverse, ParaColors.cardUvExpressSurface),
        shadows = ParaShadows.routeCardInverse,
    )
private val eJeep =
    LiveryLook(
        near =
            CardFill(
                ParaColors.commuterModeEjeep,
                ParaColors.commuterModeEjeepLine,
                ParaColors.commuterModeOnEjeep,
            ),
        list =
            CardFill(
                ParaColors.cardEjeepSurface,
                ParaColors.cardEjeepSurfaceSecondary,
                ParaColors.textPrimary,
            ),
        badge = BadgeLook(ParaColors.surfaceInverse, ParaColors.cardEjeepSurface),
        shadows = ParaShadows.routeCardInverse,
    )
private val bus =
    LiveryLook(
        near =
            CardFill(
                ParaColors.commuterModeBus,
                ParaColors.commuterModeBusLine,
                ParaColors.commuterModeOnBus,
            ),
        list =
            CardFill(
                ParaColors.cardBusFill,
                ParaColors.cardBusSurfaceSecondary,
                ParaColors.textOnFill,
            ),
        badge = BadgeLook(ParaColors.cardBusOnSurface, ParaColors.cardBusSurface),
    )
private val lrtOne =
    LiveryLook(
        near =
            CardFill(
                ParaColors.commuterModeLrt1,
                ParaColors.commuterModeLrt1Line,
                ParaColors.commuterModeOnLrt1,
            ),
        list =
            CardFill(
                ParaColors.cardLrtOneFill,
                ParaColors.mapRailLightRailWayOneTimelineSurface,
                ParaColors.textOnFill,
            ),
        badge =
            BadgeLook(
                ParaColors.cardBusOnSurface,
                ParaColors.mapRailLightRailWayOneSurface,
            ),
    )
private val lrtTwo =
    LiveryLook(
        near =
            CardFill(
                ParaColors.commuterModeLrt2,
                ParaColors.commuterModeLrt2Line,
                ParaColors.commuterModeOnLrt2,
            ),
        list =
            CardFill(
                ParaColors.cardLrtTwoFill,
                ParaColors.mapRailLightRailWayTwoTimelineSurface,
                ParaColors.textOnFill,
            ),
        badge =
            BadgeLook(
                ParaColors.cardBusOnSurface,
                ParaColors.mapRailLightRailWayTwoSurface,
            ),
    )
private val mrtThree =
    LiveryLook(
        near =
            CardFill(
                ParaColors.commuterModeMrt3,
                ParaColors.commuterModeMrt3Line,
                ParaColors.commuterModeOnMrt3,
            ),
        list =
            CardFill(
                ParaColors.cardMrtThreeFill,
                ParaColors.mapRailMetroRailWayThreeTimelineSurface,
                ParaColors.textPrimary,
            ),
        badge =
            BadgeLook(
                ParaColors.surfaceInverse,
                ParaColors.mapRailMetroRailWayThreeSurface,
            ),
    )
private val ferry =
    LiveryLook(
        near =
            CardFill(
                ParaColors.commuterModeFerry,
                ParaColors.commuterModeFerryLine,
                ParaColors.commuterModeOnFerry,
            ),
        list =
            CardFill(
                ParaColors.cardFerryFill,
                ParaColors.mapFerryTimelineSurface,
                ParaColors.textOnFill,
            ),
        badge = BadgeLook(ParaColors.cardBusOnSurface, ParaColors.mapFerrySurface),
    )
private val carousel =
    LiveryLook(
        near =
            CardFill(
                ParaColors.commuterModeCarousel,
                ParaColors.commuterModeCarouselLine,
                ParaColors.commuterModeOnCarousel,
            ),
        list =
            CardFill(
                ParaColors.cardEdsaCarouselFill,
                ParaColors.cardRedTimelineSurface,
                ParaColors.textOnFill,
            ),
        badge = BadgeLook(ParaColors.cardBusOnSurface, ParaColors.cardRedSurface),
    )

internal fun lookOf(livery: Livery): LiveryLook =
    when (livery) {
        Livery.Jeep -> jeep
        Livery.UvExpress -> uvExpress
        Livery.EJeep -> eJeep
        Livery.Bus -> bus
        Livery.LightRailWayOne -> lrtOne
        Livery.LightRailWayTwo -> lrtTwo
        Livery.MetroRailWayThree -> mrtThree
        Livery.Ferry -> ferry
        Livery.EdsaCarousel -> carousel
    }

/** A trip's rail: its card's fill, and near-black for the two liveries too light to read as one. */
internal fun railOf(livery: Livery): Color =
    when (livery) {
        Livery.UvExpress, Livery.EJeep -> ParaColors.textPrimary

        Livery.Jeep,
        Livery.Bus,
        Livery.LightRailWayOne,
        Livery.LightRailWayTwo,
        Livery.MetroRailWayThree,
        Livery.Ferry,
        Livery.EdsaCarousel,
        -> lookOf(livery).list.rest
    }
