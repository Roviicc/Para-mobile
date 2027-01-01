package ph.para.app.map

import okhttp3.Interceptor
import okhttp3.Response
import ph.para.shared.data.waitAfterRefusal
import kotlin.time.DurationUnit

private const val RETRY_AFTER = "Retry-After"

/**
 * The map library asks for a refused tile again after the seconds the answer gives, to the second.
 * This gives it the wait the rest of the app keeps to, so that phones refused together don't come
 * back together, and one where the answer gives none.
 *
 * @param onRefused told of each refusal, on a thread of the client's.
 */
internal class PoliteRequests(
    private val onRefused: () -> Unit,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val answer = chain.proceed(chain.request())
        if (answer.code != HTTP_TOO_MANY_REQUESTS) return answer
        onRefused()
        val wait = waitAfterRefusal(answer.header(RETRY_AFTER))
        return answer
            .newBuilder()
            .header(RETRY_AFTER, wait.toInt(DurationUnit.SECONDS).toString())
            .build()
    }
}

private const val HTTP_TOO_MANY_REQUESTS = 429
