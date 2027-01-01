package ph.para.app.usage

import ph.para.app.BuildConfig
import ph.para.shared.data.FailedTries
import ph.para.shared.model.ManilaDay
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FailedTriesTest {
    @Test
    fun theWorkIsHandedWhatFailedBefore() {
        val failed = FailedTries(ManilaDay("2027-02-01"), count = 2)
        assertEquals(failed, failedTriesIn(dataOf(failed)))
        assertEquals(null, failedTriesIn(dataOf(null)))
    }

    /** Para refuses a note of any other. */
    @Test
    fun theAppsVersionIsOneParaReads() =
        assertTrue(Regex("""\d{1,3}\.\d{1,3}\.\d{1,3}""").matches(BuildConfig.VERSION_NAME))
}
