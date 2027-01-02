package ph.para.app.map

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import ph.para.app.EmptyActivity
import ph.para.app.walk.DrawnWalk
import ph.para.app.walk.walkBeforeLooking
import ph.para.shared.domain.WalkToBoard
import ph.para.shared.model.LngLat
import kotlin.test.Test

/** What is said of the walk to a route near, on the map and to TalkBack. */
@RunWith(RobolectricTestRunner::class)
class WalkInWordsTest {
    @get:Rule(order = 0)
    val activity = EmptyActivity()

    @get:Rule(order = 1)
    val rule = createComposeRule()

    private var walk by mutableStateOf<DrawnWalk?>(null)

    /** 222 m apart in a straight line: 3 minutes. */
    private val ends = WalkToBoard(LngLat(121.0, 14.602), LngLat(121.0, 14.6), place = "Cubao")

    private fun found(
        ends: WalkToBoard,
        metres: Double,
    ) = DrawnWalk(ends, listOf(ends.start, ends.end), metres, isStraight = false, hasLooked = true)

    private fun show() = rule.setContent { Box { WalkInWords(walk, CameraWatch()) } }

    private fun assertSaid(words: String) {
        val isAloud =
            SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)
        rule.onNode(isAloud).assertContentDescriptionEquals(words)
    }

    @Test
    fun itsTimeShowsAtOnceAndIsSaidOnlyOnceTheStreetsWereLookedAt() {
        show()
        assertSaid("")
        walk = walkBeforeLooking(ends)
        rule.onNodeWithText("3 min walk").assertExists()
        assertSaid("")
        walk = found(ends, metres = 400.0)
        rule.onNodeWithText("5 min walk").assertExists()
        assertSaid("5 min walk to board at Cubao")
        walk = null
        assertSaid("")
    }

    @Test
    fun aRouteThatStopsAnywhereIsBoardedOnTheRoad() {
        walk = found(ends.copy(place = null), metres = 80.0)
        show()
        assertSaid("1 min walk to board on the road")
    }
}
