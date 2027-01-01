package ph.para.app.locator

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PickTrailTest {
    @Test
    fun whatWasOpenBeforeTheDotCameIsNotLookedAt() = assertFalse(PickTrail("a").isPick("a"))

    @Test
    fun theWayBackIsNoPick() {
        val trail = PickTrail(openNow = null)
        assertTrue(trail.isPick("list"))
        assertTrue(trail.isPick("route"))
        assertFalse(trail.isPick("list"))
        assertTrue(trail.isPick("route"), "picked again from the list")
    }

    @Test
    fun closedAndPickedAgainItIsLookedAtAgain() {
        val trail = PickTrail(openNow = null)
        assertTrue(trail.isPick("route"))
        assertFalse(trail.isPick(null))
        assertTrue(trail.isPick("route"))
    }
}
