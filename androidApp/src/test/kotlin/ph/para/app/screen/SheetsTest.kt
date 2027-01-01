package ph.para.app.screen

import ph.para.app.sheet.SheetRest
import ph.para.app.sheet.SheetState
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SheetsTest {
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
}
