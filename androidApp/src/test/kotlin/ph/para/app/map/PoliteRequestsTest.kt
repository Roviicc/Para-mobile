package ph.para.app.map

import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class PoliteRequestsTest {
    private var refusals = 0

    /** The wait the map library is given for an answer, in seconds. */
    private fun waitFor(
        code: Int,
        retryAfter: String?,
    ): Int? {
        val server = { request: Request ->
            Response
                .Builder()
                .request(request)
                .protocol(Protocol.HTTP_2)
                .code(code)
                .message("")
                .body("".toResponseBody())
                .apply { retryAfter?.let { header("Retry-After", it) } }
                .build()
        }
        val client =
            OkHttpClient
                .Builder()
                .addInterceptor(PoliteRequests { refusals++ })
                .addInterceptor { server(it.request()) }
                .build()
        val request = Request.Builder().url("https://tiles.para.ph/14/13698/7520.pbf").build()
        return client.newCall(request).execute().use { it.header("Retry-After")?.toInt() }
    }

    @Test
    fun aRefusedTileWaitsAsLongAsItIsToldAndALittleMore() {
        repeat(50) {
            assertContains(20..35, assertNotNull(waitFor(429, retryAfter = "20")))
            assertContains(60..75, assertNotNull(waitFor(429, retryAfter = null)))
        }
    }

    @Test
    fun anyOtherAnswerIsLeftAsItIs() = assertNull(waitFor(200, retryAfter = null))

    @Test
    fun eachRefusalIsToldAndNoOtherAnswer() {
        listOf(429, 200, 404, 503, 429).forEach { waitFor(it, retryAfter = null) }
        assertEquals(2, refusals)
    }
}
