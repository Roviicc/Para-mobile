package ph.para.shared.data

import io.ktor.client.HttpClient
import io.ktor.client.plugins.expectSuccess
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import kotlinx.io.IOException
import kotlinx.serialization.json.JsonObject

/** A file's copy on the phone, read. */
internal class Kept<T>(
    val value: T,
    val etag: String?,
)

/** What came of asking for a file. */
internal sealed interface Answer<out T> {
    /** The file as it is now. */
    class Fresh<T>(
        val value: T,
    ) : Answer<T>

    /** No network, a server's error, or a page in place of the file. */
    class None(
        val reason: String,
        val cause: Exception? = null,
    ) : Answer<Nothing>
}

/** Asks for one published file at a time, and keeps the last good copy of each. */
internal class MapFiles(
    private val client: HttpClient,
    private val store: MapFileStore,
) {
    /** The copy kept of a file. Null when there is none, or this build can't read it. */
    suspend fun <T> kept(
        url: String,
        read: (JsonObject) -> T,
    ): Kept<T>? {
        val file = readStore(url)
        val json = file?.text?.let(::jsonObjectOrNull) ?: return null
        return try {
            Kept(read(json), file.etag)
        } catch (_: RefusedFileException) {
            // Kept by a build that read another shape: as good as none.
            null
        }
    }

    /**
     * Asks whether the file changed since `kept`, and keeps the new one when it did.
     *
     * @throws RefusedFileException when it is JSON, but not a file this build takes. It is not kept.
     */
    suspend fun <T> ask(
        url: String,
        kept: Kept<T>?,
        read: (JsonObject) -> T,
    ): Answer<T> =
        try {
            val response =
                client.get(url) {
                    // Any status is an answer here, whatever the app's client is set to.
                    expectSuccess = false
                    kept?.etag?.let { header(HttpHeaders.IfNoneMatch, it) }
                }
            when {
                response.status == HttpStatusCode.NotModified && kept != null -> {
                    Answer.Fresh(kept.value)
                }

                response.status == HttpStatusCode.OK -> {
                    fresh(url, response.bodyAsText(), response.headers[HttpHeaders.ETag], read)
                }

                else -> {
                    Answer.None("$url answered ${response.status}")
                }
            }
        } catch (error: IOException) {
            Answer.None("$url did not answer", error)
        }

    private suspend fun <T> fresh(
        url: String,
        text: String,
        etag: String?,
        read: (JsonObject) -> T,
    ): Answer<T> {
        val json = jsonObjectOrNull(text) ?: return Answer.None("$url answered with no JSON")
        val value = read(json)
        writeStore(url, KeptFile(text, etag))
        return Answer.Fresh(value)
    }

    private suspend fun readStore(url: String): KeptFile? =
        try {
            store.read(url)
        } catch (_: IOException) {
            // A copy that can't be read is as good as none.
            null
        }

    private suspend fun writeStore(
        url: String,
        file: KeptFile,
    ) {
        try {
            store.write(url, file)
        } catch (_: IOException) {
            // A full phone keeps no copy. The file just read is still good to show.
            return
        }
    }
}
