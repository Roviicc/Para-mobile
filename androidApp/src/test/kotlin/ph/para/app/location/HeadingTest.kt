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

    /**
     * A phone whose top faces [heading].
     *
     * @param tipped how far its top is lifted: nought lies flat, and 90 is upright.
     * @param leant how far it is then rolled to its right about its own length.
     */
    private fun phone(
        heading: Int,
        tipped: Int = 0,
        leant: Int = 0,
    ): FloatArray {
        val (east, north) = sin(rad(heading)) to cos(rad(heading))
        val (up, flat) = sin(rad(tipped)) to cos(rad(tipped))
        val (over, level) = sin(rad(leant)) to cos(rad(leant))
        // Each direction's east, north and up.
        val side = listOf(north, -east, 0.0)
        val top = listOf(east * flat, north * flat, up)
        val face = listOf(-east * up, -north * up, flat)
        val right = side.zip(face) { a, b -> a * level - b * over }
        val out = side.zip(face) { a, b -> a * over + b * level }
        return List(3) { listOf(right[it], top[it], out[it]) }
            .flatten()
            .map { it.toFloat() }
            .toFloatArray()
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
        (-40..150 step 10).forEach {
            val heading = headingOf(phone(75, tipped = it), Surface.ROTATION_0)
            assertFaces(75f, heading, words = "tipped up by $it")
        }
    }

    @Test
    fun leaningAFlatPhoneToASideTurnsNothing() {
        (-60..60 step 15).forEach {
            val heading = headingOf(phone(75, leant = it), Surface.ROTATION_0)
            assertFaces(75f, heading, words = "leant by $it")
        }
    }

    @Test
    fun onAScreenTurnedOnItsSideItIsTheWayThatSideFaces() {
        assertFaces(150f, headingOf(phone(60), Surface.ROTATION_90))
        assertFaces(240f, headingOf(phone(60), Surface.ROTATION_180))
        assertFaces(330f, headingOf(phone(60), Surface.ROTATION_270))
    }

    /** Its right edge up and its face to whoever looks at it, who looks north. */
    @Test
    fun heldUprightOnItsSideItFacesTheWayItsBackDoes() {
        val matrix = floatArrayOf(0f, -1f, 0f, 0f, 0f, -1f, 1f, 0f, 0f)
        assertFaces(0f, headingOf(matrix, Surface.ROTATION_90))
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
