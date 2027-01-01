package ph.para.shared.data

import io.ktor.client.HttpClient
import io.ktor.client.plugins.expectSuccess
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.content.TextContent
import kotlinx.serialization.json.Json
import ph.para.shared.model.UsageNote
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.seconds

/** A note is not kept for longer, so no wait need be. */
private val LONGEST_WAIT = 30.days

/**
 * What came of sending a note.
 *
 * @property status null when nothing answered.
 * @property retryAfter how long the server asks to be left alone. Null when it didn't say.
 */
public class SendAnswer(
    public val status: Int?,
    public val retryAfter: Duration? = null,
)

/**
 * The one place that sends anything of a phone's use: a [UsageNote], and nothing beside it. The
 * headers are the same from every phone.
 *
 * @param client the app's own, with its platform's engine.
 * @param url [ADDRESS], or a stand-in for trying it out.
 */
public class UsageNoteSender(
    client: HttpClient,
    private val url: String,
) {
    /** A note goes to its address or nowhere: a redirect is an answer like any other. */
    private val client = client.config { followRedirects = false }

    public suspend fun send(note: UsageNote): SendAnswer =
        attempt {
            val response =
                client.post(url) {
                    expectSuccess = false
                    header(HttpHeaders.UserAgent, "Para-Android")
                    setBody(TextContent(Json.encodeToString(note), ContentType.Application.Json))
                }
            SendAnswer(response.status.value, waitOf(response.headers[HttpHeaders.RetryAfter]))
        }.getOrDefault(SendAnswer(status = null))

    public companion object {
        /** Promised by Para's `workers/site/README.md`. */
        public const val ADDRESS: String = "https://para.ph/api/counts"
    }
}

private fun waitOf(retryAfter: String?): Duration? =
    retryAfter
        ?.trim()
        ?.toLongOrNull()
        ?.takeIf { it > 0 }
        ?.seconds
        ?.coerceAtMost(LONGEST_WAIT)
