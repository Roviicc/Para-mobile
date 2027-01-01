package ph.para.shared.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class NameMatchTest {
    private fun match(
        typed: String,
        name: String,
    ) = matchFolded(foldForSearch(typed), foldForSearch(name))

    @Test
    fun aNameIsReadWithNoMarksCaseOrPunctuation() {
        assertEquals("dona soledad ave", foldForSearch("  Doña  Soledad-Ave. "))
        assertEquals("dona", foldForSearch("Don\u0303a"))
    }

    @Test
    fun theCloserTheMatchTheBetter() {
        assertEquals(MatchQuality.Whole, match("quiapo", "Quiapo"))
        assertEquals(MatchQuality.Start, match("qui", "Quiapo"))
        assertEquals(MatchQuality.Word, match("quiapo", "Pasig Quiapo Babaan"))
        assertEquals(MatchQuality.Inside, match("iapo", "Quiapo"))
    }

    @Test
    fun aTypoIsForgivenInLongerWordsOnly() {
        assertEquals(MatchQuality.Typo, match("qiuapo", "Quiapo"))
        assertEquals(MatchQuality.Typo, match("baclran", "SM Baclaran"))
        assertNull(match("qia", "Quiapo"))
        assertNull(match("cubao", "Quiapo"))
    }

    @Test
    fun nothingTypedMatchesNothing() = assertNull(match(" ", "Quiapo"))
}
