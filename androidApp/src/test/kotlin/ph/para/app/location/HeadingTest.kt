package ph.para.app.location

import android.view.Surface
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HeadingTest {
    private fun rad(degrees: Int) = Math.toRadians(degrees.toDouble())

    /** A phone whose top faces [heading], tipped up by [tipped]: nought lies flat, and 90 is upright. */
    private fun phone(
        heading: Int,
        tipped: Int = 0,
    ): FloatArray {
        val (east, north) = sin(rad(heading)) to cos(rad(heading))
        val (up, flat) = sin(rad(tipped)) to cos(rad(tipped))
        // A row for each of east, north and up, and a column for each of right, top and out.
        return listOf(
            north,
            east * flat,
            -east * up,
            -east,
            north * flat,
            -north * up,
            0.0,
            up,
            flat,
        ).map { it.toFloat() }.toFloatArray()
    }

    private fun assertFaces(
        expected: Float,
        heading: Float,
        words: String = "",
    ) = assertTrue(abs(turnBetween(expected, heading)) < 0.01f, "$words: $heading")

    @Test
    fun itIsTheWayTheTopOfAFlatPhoneFaces() {
        listOf(0, 60, 179, 270, 359).forEach {
            assertFaces(it.toFloat(), headingOf(phone(it), Surface.ROTATION_0))
        }
    }

    @Test
    fun tippingThePhoneUpAndPastUprightTurnsNothing() {
        (0..120 step 10).forEach {
            val heading = headingOf(phone(75, tipped = it), Surface.ROTATION_0)
            assertFaces(75f, heading, words = "tipped up by $it")
        }
    }

    @Test
    fun onAScreenTurnedOnItsSideItIsTheWayThatSideFaces() {
        assertFaces(150f, headingOf(phone(60), Surface.ROTATION_90))
        assertFaces(240f, headingOf(phone(60), Surface.ROTATION_180))
        assertFaces(330f, headingOf(phone(60), Surface.ROTATION_270))
    }

    @Test
    fun aTurnIsMeasuredTheShortWayRound() {
        assertEquals(2f, turnBetween(359f, 1f))
        assertEquals(-2f, turnBetween(1f, 359f))
        assertEquals(90f, turnBetween(0f, 90f))
    }

    private suspend fun turns(
        isStill: Boolean,
        vararg headings: Float,
    ) = headings
        .asList()
        .asFlow()
        .inTurns { isStill }
        .toList()

    @Test
    fun aShiverIsNoTurn() =
        runTest {
            val turns = turns(isStill = false, 359f, 0f, 1f, 2f, 4f, 3f, 7f)
            assertEquals(listOf(359f, 2f, 7f), turns)
        }

    @Test
    fun withNoAnimationsItTurnsInStepsOf15Degrees() =
        runTest {
            val round = FloatArray(61) { it.toFloat() }
            assertEquals(listOf(0f, 15f, 30f, 45f, 60f), turns(isStill = true, *round))
        }
}
