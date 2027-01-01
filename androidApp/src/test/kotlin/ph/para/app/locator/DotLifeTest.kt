package ph.para.app.locator

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val NOW = 1_000_000L

class DotLifeTest {
    @Test
    fun itIsGladAsItComesAndForThreeSeconds() {
        val life = DotLife().arrived(NOW)
        assertEquals(DotMood.Happy, life.faceAt(NOW).mood)
        assertEquals(DotMood.Happy, life.faceAt(NOW + 2_999).mood)
    }

    @Test
    fun aTapMakesItJump() {
        val life = DotLife().tapped(NOW, roll = 0f)
        assertEquals(DotFace.Boing, life.faceAt(NOW), "never cross at the first")
        assertEquals(DotFace.Huff, life.tapped(NOW + 2_100, roll = 0.2f).faceAt(NOW + 2_100))
        assertEquals(DotFace.Boing, life.tapped(NOW + 2_100, roll = 0.3f).faceAt(NOW + 2_100))
    }

    @Test
    fun threeQuickTapsMakeItCross() {
        val quick = DotLife().tapped(NOW, 1f).tapped(NOW + 300, 1f).tapped(NOW + 600, 1f)
        assertEquals(DotFace.Glare, quick.faceAt(NOW + 600))
        assertEquals(DotFace.Glare, quick.faceAt(NOW + 3_500))
        val slow = DotLife().tapped(NOW, 1f).tapped(NOW + 1_500, 1f).tapped(NOW + 3_000, 1f)
        assertEquals(DotFace.Boing, slow.faceAt(NOW + 3_000))
    }

    @Test
    fun itIsGladOnTheMove() {
        val life = DotLife().moving(speedMps = 1.2f, NOW)
        assertEquals(DotMood.Happy, life.faceAt(NOW + 60_000).mood)
    }

    @Test
    fun itDozesAfterFiveMinutesStandingStill() {
        val life = DotLife().moving(speedMps = 0f, NOW).moving(speedMps = 0.2f, NOW + 200_000)
        assertEquals(DotFace.Sleepy, life.faceAt(NOW + 300_000))
        val awake = life.moving(speedMps = 0.8f, NOW + 250_000).moving(0f, NOW + 260_000)
        assertTrue(awake.faceAt(NOW + 300_000) != DotFace.Sleepy)
    }

    /** From the website's own faceFor('neutral', slot * 5000, 0) and with one tap behind it. */
    @Test
    fun leftToItselfItsFacesAreTheWebsites() {
        val faces = (0L..11L).map { DotLife().faceAt(it * 5_000) }
        assertEquals(WEBSITE_FACES, faces.joinToString(" ") { it.name.lowercase() })
    }
}

private const val WEBSITE_FACES =
    "hop glance glance curious glance glance " +
        "hop smile glance smile smile hop"
