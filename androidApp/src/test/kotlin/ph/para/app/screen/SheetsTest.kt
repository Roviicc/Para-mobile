package ph.para.app.screen

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import ph.para.app.EmptyActivity
import ph.para.app.sheet.SheetRest
import ph.para.app.sheet.SheetState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class SheetsTest {
    @get:Rule(order = 0)
    val activity = EmptyActivity()

    @get:Rule(order = 1)
    val rule = createComposeRule()

    private fun sheet() = SheetState(SheetRest.Full)

    private val sheets = Sheets(sheet(), sheet(), sheet(), sheet(), sheet())

    @Test
    fun aCardOpenedOverAListGlidesInFromIt() {
        assertTrue(sheets.glidesIn(from = sheets.near, to = sheets.route))
        assertTrue(sheets.glidesIn(from = sheets.list, to = sheets.route))
        assertTrue(sheets.glidesIn(from = sheets.near, to = sheets.list))
        assertTrue(sheets.glidesIn(from = sheets.search, to = sheets.route))
    }

    @Test
    fun aCardOpenedFromTheBareMapStandsAtItsHeight() {
        assertFalse(sheets.glidesIn(from = sheets.explore, to = sheets.route))
        assertFalse(sheets.glidesIn(from = sheets.explore, to = sheets.list))
    }

    @Test
    fun aCardThatComesBackStandsWhereItWasLeft() {
        assertFalse(sheets.glidesIn(from = sheets.route, to = sheets.list))
        assertFalse(sheets.glidesIn(from = sheets.route, to = sheets.near))
        assertFalse(sheets.glidesIn(from = sheets.route, to = sheets.search))
    }

    @Test
    fun theSearchIsRaisedAndLowered() {
        assertTrue(sheets.glidesIn(from = sheets.near, to = sheets.search))
        assertTrue(sheets.glidesIn(from = sheets.explore, to = sheets.search))
        assertTrue(sheets.glidesIn(from = sheets.search, to = sheets.near))
        assertFalse(sheets.glidesIn(from = sheets.search, to = sheets.explore))
    }

    private var isSearching by mutableStateOf(false)

    /** And a second time too, when it was last let go somewhere lower. */
    @Test
    fun theSearchGoesToFullHeightHoweverItWasLeft() {
        val near = SheetState(SheetRest.Share(0.5f))
        val search = SheetState(SheetRest.Low)
        val own = Sheets(sheet(), near, sheet(), sheet(), search)
        listOf(near, search).forEach { it.measure(800f, contentDp = null) }
        rule.setContent { own.glidingTo(if (isSearching) search else near) }
        rule.runOnIdle { isSearching = true }
        rule.runOnIdle {
            assertEquals(SheetRest.Full, search.rest)
            assertEquals(near.shownDp, search.shownDp)
        }
        // Back down where it was.
        rule.runOnIdle { isSearching = false }
        rule.runOnIdle { assertEquals(SheetRest.Share(0.5f), near.rest) }
    }
}
