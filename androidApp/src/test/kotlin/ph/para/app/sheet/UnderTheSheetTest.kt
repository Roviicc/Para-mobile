package ph.para.app.sheet

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import ph.para.app.EmptyActivity
import kotlin.test.Test
import kotlin.test.assertEquals

/** What TalkBack finds of the map over a sheet. Whatever a later part lies over is out of its reach. */
@RunWith(RobolectricTestRunner::class)
class UnderTheSheetTest {
    @get:Rule(order = 0)
    val activity = EmptyActivity()

    @get:Rule(order = 1)
    val rule = createComposeRule()

    /** The sheet is as tall as the map however low it stands, and the rest of it is off the screen. */
    @Test
    fun aSheetStartsWhereItIsDrawnAndLeavesTheMapOverItInReach() {
        val state = SheetState(SheetRest.Share(0.5f))
        rule.setContent {
            CardSheet("A trip", isDocked = false, state, goesToTheTop = false) {
                Box(Modifier.fillMaxSize())
            }
        }
        val sheet = rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.PaneTitle))
        val screen =
            rule
                .onRoot()
                .fetchSemanticsNode()
                .size.height
        assertEquals(
            expected = screen - state.shownDp,
            actual = sheet.fetchSemanticsNode().boundsInRoot.top,
            absoluteTolerance = 1f,
        )
    }
}
