package ph.para.shared.domain

import ph.para.shared.model.WayFacts
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** What each way costs a walker, as the website's walk-ways.ts has it. */
class WalkKindTest {
    private val road = WayFacts(wayClass = "secondary")
    private val footway = WayFacts(wayClass = "path", subclass = "footway")

    private fun costOf(way: WayFacts) = assertNotNull(walkKind(way), "$way").costFactor

    @Test
    fun aPlainStreetOrFootwayCostsItsMetres() {
        assertEquals(1.0, costOf(road))
        assertEquals(1.0, costOf(footway))
        assertEquals(1.0, costOf(footway.copy(brunnel = "bridge", layer = 1)))
    }

    @Test
    fun stepsFlyoversAndRoadsWithAFootwayBesideThemCostALittleMore() {
        assertEquals(1.3, costOf(footway.copy(subclass = "steps")))
        assertEquals(1.2, costOf(road.copy(brunnel = "bridge", layer = 1)))
        assertEquals(1.05, costOf(road.copy(foot = "use_sidepath")))
    }

    @Test
    fun aClosedWayCostsThreeTimesItsMetresUnlessWalkersMayUseIt() {
        assertEquals(3.0, costOf(road.copy(access = "no")))
        assertEquals(1.0, costOf(road.copy(access = "no", foot = "yes")))
    }

    @Test
    fun noWalkerUsesWhatIsNotForThem() {
        listOf(
            WayFacts(wayClass = "motorway"),
            WayFacts(wayClass = "trunk"),
            WayFacts(wayClass = "path", subclass = "platform"),
            road.copy(brunnel = "tunnel"),
            road.copy(foot = "no"),
            road.copy(isRamp = true),
            footway.copy(isIndoor = true),
            WayFacts(),
        ).forEach { assertNull(walkKind(it), "$it") }
    }
}
