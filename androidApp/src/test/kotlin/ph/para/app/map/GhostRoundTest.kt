package ph.para.app.map

import ph.para.app.locator.SoulFlight
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GhostRoundTest {
    @Test
    fun itFliesOutAndHomeAndTheDotWaitsForIt() {
        val round = GhostRound(wasAway = false)
        round.follow(isAway = true, isCardOpen = false)
        assertEquals(SoulFlight.Out, round.flight)
        round.onLanded()
        assertTrue(round.isOut)
        round.follow(isAway = false, isCardOpen = false)
        assertEquals(SoulFlight.Home, round.flight)
        assertTrue(round.isOut, "until it is home")
        round.onLanded()
        assertFalse(round.isOut)
        round.follow(isAway = false, isCardOpen = false)
        assertFalse(round.isOut)
    }

    @Test
    fun aCardThatClosesFindsItInItsPlace() {
        val round = GhostRound(wasAway = true)
        round.follow(isAway = true, isCardOpen = true)
        assertFalse(round.isOut)
        round.follow(isAway = true, isCardOpen = false)
        assertTrue(round.isOut)
        assertNull(round.flight)
    }
}
