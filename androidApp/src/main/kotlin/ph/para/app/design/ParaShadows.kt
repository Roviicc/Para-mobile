// Written by design-tokens/generate.py from Para's stylesheets. Change them there, not here.

package ph.para.app.design

import androidx.compose.ui.graphics.Color

/** The website's shadows, each a list of layers with the top one first. */
internal object ParaShadows {
    val specialButtonRest =
        listOf(
            inset(0f, 0.4f, 0f, 0f, Color(0xFFD4D4D4)),
            drop(0f, 2f, 8f, 0f, Color(0x14000000)),
            inset(0f, 3f, 3f, 0f, Color(0xCCFFFFFF)),
            inset(0f, -1f, 1f, 0f, Color(0x52000000)),
        )

    val specialButtonHover =
        listOf(
            inset(0f, 0.4f, 0f, 0f, Color(0xFFD4D4D4)),
            drop(0f, 2f, 8f, 0f, Color(0x14000000)),
            inset(0f, 16f, 11.3f, 0f, Color(0xB8D9D9D9)),
            inset(0f, -1f, 1f, 0f, Color(0x52000000)),
        )

    val specialButtonPressed =
        listOf(
            drop(0f, 2f, 8f, 0f, Color(0x14000000)),
            inset(1.5f, 3f, 2f, 0f, Color(0x6E000000)),
            inset(0f, -0.6f, 0f, 0f, Color(0x14000000)),
        )

    val primaryButtonRest =
        listOf(
            inset(0f, -1f, 2f, 0f, Color(0x66000000)),
            inset(0f, 2f, 3f, 0f, Color(0x52FFFFFF)),
            inset(0f, -0.6f, 0f, 0f, Color(0x66000000)),
            inset(0.6f, 0f, 0f, 0f, Color(0x66000000)),
            inset(-0.6f, 0f, 0f, 0f, Color(0x66000000)),
            inset(0f, 0.6f, 0f, 0f, Color(0x66000000)),
        )

    val primaryButtonHover =
        listOf(
            inset(0f, -1f, 2f, 0f, Color(0x66000000)),
            inset(0f, 11f, 10.3f, 0f, Color(0x5CFFFFFF)),
            inset(0f, -0.6f, 0f, 0f, Color(0x52000000)),
            inset(0.6f, 0f, 0f, 0f, Color(0x52000000)),
            inset(-0.6f, 0f, 0f, 0f, Color(0x52000000)),
            inset(0f, 0.6f, 0f, 0f, Color(0x52000000)),
        )

    val primaryButtonPressed =
        listOf(
            inset(-1f, -1f, 0f, 0f, Color(0x520B0B0B)),
            inset(1.5f, 3f, 2f, 0f, Color(0x80000000)),
            inset(0f, -0.6f, 0f, 0f, Color(0x3D000000)),
            inset(0.6f, 0f, 0f, 0f, Color(0x3D000000)),
            inset(-0.6f, 0f, 0f, 0f, Color(0x3D000000)),
            inset(0f, 0.6f, 0f, 0f, Color(0x3D000000)),
        )

    val routeCardPrimary =
        listOf(
            inset(0f, -2f, 4f, 0f, Color(0x3D000000)),
            inset(0f, 2f, 4f, 0f, Color(0x3DFFFFFF)),
        )

    val routeCardInverse =
        listOf(
            inset(0f, -4f, 8f, 0f, Color(0x14000000)),
            inset(0f, 3f, 8f, 0f, Color(0xA3FFFFFF)),
        )

    val routeCardFill =
        listOf(
            inset(0f, -2f, 4f, 0f, Color(0x1F000000)),
            inset(0f, 1f, 4f, 0f, Color(0x1FFFFFFF)),
        )

    val bottomSheetTopShadow =
        listOf(
            drop(0f, -3f, 8f, 0f, Color(0x142B2B2B)),
        )

    val bottomShadow =
        listOf(
            drop(0f, 3f, 8f, 0f, Color(0x142B2B2B)),
        )

    val selectedHintuanRouteTitle =
        listOf(
            drop(0f, 2f, 8f, 0f, Color(0x52000000)),
        )

    val sm =
        listOf(
            drop(0f, 3f, 12f, 0f, Color(0x1F2B2B2B)),
        )

    val large =
        listOf(
            drop(0f, -1f, 12f, 0f, Color(0x0A000000)),
            drop(0f, 8f, 16f, 2f, Color(0x172B2B2B)),
        )

    val routeStopsCardJeep =
        listOf(
            drop(0f, -1f, 12f, 0f, Color(0x1F1447E6)),
            drop(0f, 8f, 16f, 2f, Color(0x3D1447E6)),
        )

    val routeStopsCardUvExpress =
        listOf(
            drop(0f, -1f, 12f, 0f, Color(0x1FD4D4D4)),
            drop(0f, 8f, 16f, 2f, Color(0x3DD4D4D4)),
        )

    val routeStopsCardEjeep =
        listOf(
            drop(0f, -1f, 12f, 0f, Color(0x1FFAFAFA)),
            drop(0f, 8f, 16f, 2f, Color(0x3DFAFAFA)),
        )

    val routeStopsCardBus =
        listOf(
            drop(0f, -1f, 12f, 0f, Color(0x1FCA3500)),
            drop(0f, 8f, 16f, 2f, Color(0x3DCA3500)),
        )

    val routeStopsCardLightRailWayOne =
        listOf(
            drop(0f, -1f, 12f, 0f, Color(0x1F1D7739)),
            drop(0f, 8f, 16f, 2f, Color(0x3D1D7739)),
        )

    val routeStopsCardLightRailWayTwo =
        listOf(
            drop(0f, -1f, 12f, 0f, Color(0x1F4A3A6B)),
            drop(0f, 8f, 16f, 2f, Color(0x3D4A3A6B)),
        )

    val routeStopsCardMetroRailWayThree =
        listOf(
            drop(0f, -1f, 12f, 0f, Color(0x1FEDC319)),
            drop(0f, 8f, 16f, 2f, Color(0x3DEDC319)),
        )

    val routeStopsCardFerry =
        listOf(
            drop(0f, -1f, 12f, 0f, Color(0x1F003399)),
            drop(0f, 8f, 16f, 2f, Color(0x3D003399)),
        )

    val locatorDotShadow =
        listOf(
            drop(0f, 2f, 8f, 0f, Color(0x7A011B55)),
        )

    val routeCardPrimarySelected =
        listOf(
            inset(-2f, -2f, 4f, 0f, Color(0x29121212)),
            inset(3f, 3f, 8f, 0f, Color(0x8F0C0C0C)),
        )

    val routeCardInverseSelected =
        listOf(
            inset(2.5f, 2.5f, 8f, 0f, Color(0xB82F2F2F)),
            inset(-1f, -1f, 2f, 0f, Color(0x52000000)),
        )

    val tabInverse =
        listOf(
            drop(0f, -2f, 8f, 0f, Color(0x1A2B2B2B)),
        )

    val tripBandInverse =
        listOf(
            drop(0f, -2f, 4f, 0f, Color(0x1A2B2B2B)),
        )

    val signboard =
        listOf(
            inset(3f, 3f, 4f, 0f, Color(0x52000000)),
            inset(4f, 4f, 32f, 0f, Color(0x528C8C8C)),
            inset(-12f, -12f, 8f, 0f, Color(0xCCFFFFFF)),
        )
}
