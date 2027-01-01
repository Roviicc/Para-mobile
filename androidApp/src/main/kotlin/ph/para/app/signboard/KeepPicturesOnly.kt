package ph.para.app.signboard

import coil3.annotation.ExperimentalCoilApi
import coil3.network.CacheStrategy
import coil3.network.NetworkRequest
import coil3.network.NetworkResponse
import coil3.request.Options

private const val HTTP_OK = 200

/**
 * A board never changes under its name, so a kept one is never asked for again. Nothing else is
 * kept: Coil's own rule would keep a "not found" too, and the board would stay missing.
 */
@OptIn(ExperimentalCoilApi::class) // Coil's only way to say what its disk cache keeps.
internal object KeepPicturesOnly : CacheStrategy by CacheStrategy.DEFAULT {
    override suspend fun write(
        cacheResponse: NetworkResponse?,
        networkRequest: NetworkRequest,
        networkResponse: NetworkResponse,
        options: Options,
    ): CacheStrategy.WriteResult =
        if (isPicture(networkResponse)) {
            CacheStrategy.WriteResult(networkResponse)
        } else {
            CacheStrategy.WriteResult.DISABLED
        }

    /** Whether the site answered with a picture, not an error or a sign-in page. */
    fun isPicture(response: NetworkResponse): Boolean =
        response.code == HTTP_OK &&
            response.headers["Content-Type"]?.startsWith("image/") == true
}
