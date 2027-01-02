package ph.para.app.locator

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import ph.para.app.EmptyActivity
import ph.para.app.design.LocalIsStill
import ph.para.shared.model.CommuterWhere
import ph.para.shared.model.LngLat
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val MAP = "map"
private const val ACROSS = 200

/** The beam from the commuter's dot, as it is drawn: one dp to a pixel, and the dot in the middle. */
@RunWith(RobolectricTestRunner::class)
class BeamTest {
    @get:Rule(order = 0)
    val activity = EmptyActivity()

    @get:Rule(order = 1)
    val rule = createComposeRule()

    private var heading by mutableStateOf<Float?>(null)
    private var mapTurned by mutableStateOf(0f)

    private fun show() {
        val commuter = Commuter(CommuterWhere(LngLat(121.0, 14.6), accuracyM = 10.0))
        rule.setContent {
            CompositionLocalProvider(
                LocalIsStill provides true,
                LocalDensity provides Density(1f),
            ) {
                Box(Modifier.size(ACROSS.dp).testTag(MAP)) {
                    LocatorDot(
                        commuter = commuter,
                        isFollowed = true,
                        isSpent = false,
                        pokes = 0,
                        pick = Pick(key = null, lines = emptyList()),
                        heading = heading,
                        place = {
                            DotPlace(Offset(ACROSS / 2f, ACROSS / 2f), 1f, mapTurned, flat = 1f)
                        },
                        onPoke = {},
                    )
                }
            }
        }
    }

    /** What is so many dp from the dot's middle, on a way clockwise from the screen's top. */
    private fun colorAt(
        degrees: Int,
        dp: Int,
    ): Color {
        val way = Math.toRadians(degrees.toDouble())
        val x = (ACROSS / 2 + dp * kotlin.math.sin(way)).roundToInt()
        val y = (ACROSS / 2 - dp * kotlin.math.cos(way)).roundToInt()
        return rule.onNodeWithTag(MAP).captureToImage().toPixelMap()[x, y]
    }

    private fun isLit(
        degrees: Int,
        dp: Int = 40,
    ) = colorAt(degrees, dp) != colorAt(degrees, dp = 90)

    @Test
    fun withNoHeadingThereIsNoBeam() {
        show()
        (0 until 360 step 15).forEach { assertEquals(false, isLit(it), "at $it") }
    }

    @Test
    fun itPointsTheWayThePhoneFacesAndIs60DegreesWide() {
        show()
        heading = 90f
        listOf(90, 65, 115).forEach { assertTrue(isLit(it), "at $it") }
        listOf(0, 48, 132, 180, 270).forEach { assertEquals(false, isLit(it), "at $it") }
    }

    @Test
    fun itTurnsWithTheMapAndSoPointsUpOnAMapTurnedTheWayThePhoneFaces() {
        show()
        heading = 90f
        mapTurned = 90f
        assertTrue(isLit(0))
        assertEquals(false, isLit(90))
    }

    @Test
    fun itFadesAlongItsLength() {
        show()
        heading = 0f
        val (near, far) = listOf(30, 60).map { colorAt(degrees = 0, dp = it).blue }
        val (nearRed, farRed) = listOf(30, 60).map { colorAt(degrees = 0, dp = it).red }
        assertTrue(nearRed < farRed, "$nearRed, $farRed")
        assertTrue(near <= far)
        assertEquals(false, isLit(0, dp = 74))
    }
}
