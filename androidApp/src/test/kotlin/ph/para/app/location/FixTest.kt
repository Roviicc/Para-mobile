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
    ) = Fix(LngLat(lng = 121.05, lat = 14.62), accuracyM, atSecond.seconds)

    @Test
    fun theFirstFixIsTaken() = assertTrue(fix(accuracyM = 900f, atSecond = 0).replaces(null))

    @Test
    fun aBetterFixIsTakenAtOnce() =
        assertTrue(fix(accuracyM = 8f, atSecond = 1).replaces(fix(accuracyM = 900f, atSecond = 0)))

    @Test
    fun aRougherFixWaitsUntilTheBetterOneIsOld() {
        val satellite = fix(accuracyM = 8f, atSecond = 0)
        assertFalse(fix(accuracyM = 900f, atSecond = 5).replaces(satellite))
        assertTrue(fix(accuracyM = 900f, atSecond = 11).replaces(satellite))
    }
}
