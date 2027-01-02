package ph.para.app.sheet

import androidx.activity.ComponentActivity
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import ph.para.app.EmptyActivity
import ph.para.app.design.LocalIsStill
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val STATUS_BAR = 24
private val MAP = Color.Green

/** A sheet at the screen's top, and on its way there. A pixel is a dp here. */
@RunWith(RobolectricTestRunner::class)
class SheetAtTopTest {
    @get:Rule(order = 0)
    val activity = EmptyActivity()

    @get:Rule(order = 1)
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val state = SheetState(SheetRest.Full)
    private val screen get() =
        rule
            .onRoot()
            .fetchSemanticsNode()
            .size.height
            .toFloat()

    private fun show(
        goesToTheTop: Boolean = true,
        fittedDp: Int? = null,
        isStill: Boolean = false,
    ) {
        rule.runOnUiThread {
            WindowCompat.setDecorFitsSystemWindows(rule.activity.window, false)
        }
        rule.setContent {
            CompositionLocalProvider(LocalIsStill provides isStill) {
                Box(Modifier.fillMaxSize().background(MAP)) {
                    CardSheet(
                        title = "Routes",
                        isDocked = false,
                        state = state,
                        isFitted = fittedDp != null,
                        goesToTheTop = goesToTheTop,
                    ) { room ->
                        Box(Modifier.fillMaxWidth().height(40.dp).testTag("field"))
                        if (fittedDp != null) {
                            Column(Modifier.verticalScroll(ScrollState(0))) {
                                Box(Modifier.height(minOf(fittedDp.dp, room.atMost - 40.dp)))
                            }
                        }
                    }
                }
            }
        }
        val bars =
            WindowInsetsCompat
                .Builder()
                .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, STATUS_BAR, 0, 0))
                .build()
        rule.runOnUiThread {
            ViewCompat.dispatchApplyWindowInsets(rule.activity.window.decorView, bars)
        }
        rule.waitForIdle()
    }

    private val field
        get() = rule.onNodeWithTag("field").fetchSemanticsNode().boundsInRoot

    private val handle
        get() = rule.onNodeWithContentDescription("Lower this card")

    private fun colorAt(y: Float): Color {
        val picture = rule.onRoot().captureToImage().toPixelMap()
        return picture[picture.width / 2, y.roundToInt()]
    }

    /** What is drawn in the corner of the sheet, whose top is so far down. */
    private fun cornerAt(top: Float): Color =
        rule.onRoot().captureToImage().toPixelMap()[0, top.roundToInt() + 1]

    /** The map, which the sheet's shadow may darken a little. */
    private fun assertMap(color: Color) =
        assertTrue(color.red < 0.1f && color.green > 0.9f, "$color")

    private fun pullDownBy(dp: Float) {
        rule.runOnIdle { state.dragBy(-dp) }
        rule.waitForIdle()
    }

    @Test
    fun atFullHeightItIsWhiteToTheScreensTopWithSquareCornersAndNoHandle() {
        show()
        assertEquals(screen, state.shownDp)
        assertEquals(Color.White, colorAt(0f))
        assertEquals(Color.White, cornerAt(0f))
        assertEquals(Color.White, colorAt(10f))
        assertEquals(STATUS_BAR + 12f, field.top)
    }

    @Test
    fun theHandleAndTheCornersComeBackOverTheLast64Dp() {
        show()
        pullDownBy(32f)
        // Halfway: 23 under its top, and half of the way down to 36.
        assertEquals(32f + 29.5f, field.top, absoluteTolerance = 1f)
        val half = colorAt(32f + 10)
        assertTrue(half != Color.White)
        pullDownBy(32f)
        assertEquals(64f + 23, field.top, absoluteTolerance = 1f)
        assertTrue(colorAt(64f + 10).red < half.red)
        assertMap(cornerAt(64f))
        assertMap(colorAt(10f))
    }

    @Test
    fun withNoAnimationsThereIsNothingInBetween() {
        show(isStill = true)
        assertEquals(STATUS_BAR + 12f, field.top)
        pullDownBy(2f)
        assertEquals(2f + 23, field.top)
        val whole = colorAt(2f + 10)
        pullDownBy(100f)
        assertEquals(whole, colorAt(102f + 10))
    }

    @Test
    fun anOpenTripStopsUnderTheStatusBarAndKeepsItsHandle() {
        show(goesToTheTop = false)
        assertEquals(screen - STATUS_BAR, state.shownDp)
        assertEquals(STATUS_BAR + 23f, field.top)
        assertTrue(colorAt(STATUS_BAR + 10f) != Color.White)
        assertMap(colorAt(STATUS_BAR - 2f))
    }

    @Test
    fun aShortCardKeepsItsHandle() {
        show(fittedDp = 200)
        assertEquals(263f, state.shownDp)
        assertTrue(colorAt(screen - 263 + 10) != Color.White)
    }

    @Test
    fun aCardAsTallAsTheMapGoesAllTheWayUp() {
        show(fittedDp = 5_000)
        assertEquals(screen, state.shownDp)
        assertEquals(STATUS_BAR + 12f, field.top)
        assertEquals(Color.White, colorAt(screen - 1))
    }

    @Test
    fun talkBackStillLowersASheetWhoseHandleIsNotDrawn() {
        show()
        handle.assertIsDisplayed()
        handle.performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        assertEquals(SheetRest.Low, state.rest)
    }
}
