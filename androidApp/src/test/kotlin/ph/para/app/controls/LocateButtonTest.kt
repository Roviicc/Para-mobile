package ph.para.app.controls

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import ph.para.app.EmptyActivity
import kotlin.test.Test
import kotlin.test.assertEquals

/** What "Where am I" is called, and what TalkBack is told as it changes. */
@RunWith(RobolectricTestRunner::class)
class LocateButtonTest {
    @get:Rule(order = 0)
    val activity = EmptyActivity()

    @get:Rule(order = 1)
    val rule = createComposeRule()

    private var look by mutableStateOf(LocateLook.Off)
    private var heading by mutableStateOf<Float?>(60f)
    private var taps = 0

    private fun show(first: LocateLook) {
        look = first
        rule.setContent { LocateButton(look, { heading }, onTap = { taps++ }) }
    }

    private fun assertCalled(words: String) {
        rule.onNode(hasClickAction()).assertContentDescriptionEquals(words)
    }

    private fun assertSaid(words: String) {
        val isAloud =
            SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)
        rule.onNode(isAloud).assertContentDescriptionEquals(words)
    }

    @Test
    fun itsNameSaysWhereTheMapIsAndWhatATapDoes() {
        show(LocateLook.Off)
        assertCalled("Turn on my location")
        look = LocateLook.Away
        assertCalled("Not following you. Show where I am")
        look = LocateLook.Following
        assertCalled("Following you. Turn the map the way I face")
        look = LocateLook.Turning
        assertCalled("Map turns with you. Put north up")
    }

    @Test
    fun withNoHeadingItNeverOffersToTurnTheMap() {
        heading = null
        show(LocateLook.Following)
        assertCalled("Following you. Show where I am")
    }

    @Test
    fun eachChangeIsSaidAndNothingAsItFirstShows() {
        show(LocateLook.Away)
        assertSaid("")
        look = LocateLook.Following
        assertSaid("Following you")
        look = LocateLook.Turning
        assertSaid("Map turns with you")
        look = LocateLook.Following
        assertSaid("North is up")
        look = LocateLook.Away
        assertSaid("Not following you")
        look = LocateLook.Off
        assertSaid("")
    }

    @Test
    fun aHeadingThatComesOrGoesIsNotSaid() {
        show(LocateLook.Away)
        look = LocateLook.Following
        assertSaid("Following you")
        heading = null
        assertSaid("Following you")
    }

    @Test
    fun aTapIsPassedOn() {
        show(LocateLook.Following)
        rule.onNode(hasClickAction()).performClick()
        assertEquals(1, taps)
    }
}
