package ph.para.app.location

import ph.para.shared.model.LngLat
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class FixTest {
    private fun fix(
        accuracyM: Float,
        atSecond: Int,
        provider: String = "gps",
    ) = Fix(provider, LngLat(lng = 121.05, lat = 14.62), accuracyM, atSecond.seconds)

    @Test
    fun theFirstFixIsTaken() = assertTrue(fix(accuracyM = 900f, atSecond = 0).replaces(null))

    @Test
    fun aBetterFixIsTakenAtOnce() {
        val tower = fix(accuracyM = 900f, atSecond = 0, provider = "network")
        assertTrue(fix(accuracyM = 8f, atSecond = 1).replaces(tower))
    }

    @Test
    fun anotherProvidersRougherFixWaitsUntilTheBetterOneIsOld() {
        val satellite = fix(accuracyM = 8f, atSecond = 0)
        assertFalse(fix(900f, atSecond = 5, provider = "network").replaces(satellite))
        assertTrue(fix(900f, atSecond = 11, provider = "network").replaces(satellite))
    }

    @Test
    fun aProvidersOwnNextFixIsFollowedThoughALittleRougher() =
        assertTrue(fix(accuracyM = 5f, atSecond = 1).replaces(fix(accuracyM = 4f, atSecond = 0)))

    @Test
    fun aFixNamesNoPlaceInItsText() = assertFalse("121" in fix(8f, atSecond = 0).toString())
}
