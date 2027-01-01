package ph.para.app.signboard

import coil3.network.NetworkHeaders
import coil3.network.NetworkResponse
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class KeepPicturesOnlyTest {
    private fun answer(
        code: Int,
        type: String,
    ) = NetworkResponse(
        code = code,
        headers = NetworkHeaders.Builder().set("Content-Type", type).build(),
    )

    @Test
    fun aPictureIsKept() {
        assertTrue(KeepPicturesOnly.isPicture(answer(200, "image/svg+xml")))
    }

    @Test
    fun aMissingBoardIsNotKept() {
        assertFalse(KeepPicturesOnly.isPicture(answer(404, "image/svg+xml")))
    }

    @Test
    fun aPageInPlaceOfAPictureIsNotKept() {
        assertFalse(KeepPicturesOnly.isPicture(answer(200, "text/html")))
    }
}
