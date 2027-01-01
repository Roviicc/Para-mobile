package ph.para.app.locator

import androidx.compose.ui.geometry.Offset
import kotlin.test.Test
import kotlin.test.assertEquals

private const val CLOSE = 0.01f

class DotPoseTest {
    @Test
    fun itBreathesOutAndBackInTwoSeconds() {
        assertEquals(1f, DotFace.Glance.bodyAt(0f, 0f).wide, CLOSE)
        assertEquals(1.15f, DotFace.Glance.bodyAt(1_000f, 0f).wide, CLOSE)
        assertEquals(1f, DotFace.Glance.bodyAt(2_000f, 0f).wide, CLOSE)
    }

    @Test
    fun aJumpGoesUpAndEndsInABreath() {
        assertEquals(-6f, DotFace.Boing.bodyAt(5_000f, 300f).y, CLOSE)
        assertEquals(1f, DotFace.Boing.bodyAt(5_000f, 750f).wide, CLOSE)
    }

    @Test
    fun itsEyesDartAndRest() {
        assertEquals(4f, DotFace.Glance.eyesAt(1_000f, isLooking = false).x, CLOSE)
        assertEquals(-2f, DotFace.Glance.eyesAt(2_000f, isLooking = false).x, CLOSE)
        assertEquals(0f, DotFace.Glance.eyesAt(2_000f, isLooking = true).x, CLOSE)
    }

    @Test
    fun aBlinkShutsThem() {
        assertEquals(
            0.1f,
            DotFace.Glance
                .eyesAt(5_035f, isLooking = false)
                .first.tall,
            CLOSE,
        )
        assertEquals(
            1f,
            DotFace.Glance
                .eyesAt(4_000f, isLooking = false)
                .first.tall,
            CLOSE,
        )
    }

    /** From the website's own soulPose, with the dot 100 across and 40 down from the middle. */
    @Test
    fun theGhostFliesAsTheWebsites() {
        val dot = Offset(100f, 40f)
        assertEquals(0f, SoulFlight.Out.poseAt(0f, dot).scale, CLOSE)
        assertEquals(1.09f, SoulFlight.Out.poseAt(0.15f, dot).scale, CLOSE)
        assertEquals(
            50f,
            SoulFlight.Out
                .poseAt(0.65f, dot)
                .offset.x,
            CLOSE,
        )
        assertEquals(
            0f,
            SoulFlight.Out
                .poseAt(1f, dot)
                .offset.x,
            CLOSE,
        )
        assertEquals(
            50f,
            SoulFlight.Home
                .poseAt(0.35f, dot)
                .offset.x,
            CLOSE,
        )
        assertEquals(1.2f, SoulFlight.Home.poseAt(0.82f, dot).scale, CLOSE)
        assertEquals(0f, SoulFlight.Home.poseAt(1f, dot).scale, CLOSE)
    }
}
