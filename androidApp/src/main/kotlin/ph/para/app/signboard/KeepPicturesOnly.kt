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
@OptIn(ExperimentalCoilApi::class) // As above.
internal object KeepPicturesOnly : CacheStrategy by CacheStrategy.DEFAULT {
    override suspend fun write(
        cacheResponse: NetworkResponse?,
        networkRequest: NetworkRequest,
        networkResponse: NetworkResponse,
        options: Options,
    ): CacheStrategy.WriteResult {
        val isPicture =
            networkResponse.code == HTTP_OK &&
                networkResponse.headers["Content-Type"]?.startsWith("image/") == true
        return if (isPicture) {
            CacheStrategy.WriteResult(networkResponse)
        } else {
            CacheStrategy.WriteResult.DISABLED
        }
    }
}
