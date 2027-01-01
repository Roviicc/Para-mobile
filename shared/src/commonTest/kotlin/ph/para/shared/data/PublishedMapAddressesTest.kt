package ph.para.shared.data

import kotlin.test.Test
import kotlin.test.assertEquals

class PublishedMapAddressesTest {
    @Test
    fun theIndexIsReadAtTheShapeThisBuildKnows() {
        assertEquals("https://para.ph/data/index.v6.json", PublishedMapAddresses.INDEX_URL)
    }

    @Test
    fun aLineFileIsNamedByItsDirection() {
        assertEquals(
            "https://para.ph/data/lines/035d8d0e.json",
            PublishedMapAddresses.lineUrl("035d8d0e"),
        )
    }

    @Test
    fun aSignboardIsNamedByItsFile() {
        assertEquals(
            "https://para.ph/data/signboards/0d7b7154.svg",
            PublishedMapAddresses.signboardUrl("0d7b7154.svg"),
        )
    }

    @Test
    fun everyStyleComesFromParasOwnTilesServer() {
        assertEquals(
            listOf(
                "https://tiles.para.ph/styles/liberty",
                "https://tiles.para.ph/styles/positron",
                "https://tiles.para.ph/styles/fiord",
            ),
            BasemapStyle.entries.map(PublishedMapAddresses::styleUrl),
        )
    }
}
