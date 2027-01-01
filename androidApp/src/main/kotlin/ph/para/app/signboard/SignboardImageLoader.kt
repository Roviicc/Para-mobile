package ph.para.app.signboard

import coil3.ImageLoader
import coil3.PlatformContext
import coil3.annotation.ExperimentalCoilApi
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.network.CacheStrategy
import coil3.network.NetworkFetcher
import coil3.network.ktor3.asNetworkClient
import coil3.serviceLoaderEnabled
import coil3.svg.SvgDecoder
import io.ktor.client.HttpClient

private const val CACHE_MAX_BYTES = 20L * 1024 * 1024

/**
 * What draws the signboard pictures, the app's only pictures from the network. It asks with the
 * app's own client, and keeps what came on the phone, so that a board seen once shows offline.
 *
 * @param onRefused the site answered that it is asked too much.
 */
@OptIn(ExperimentalCoilApi::class) // Coil's only way to say what its disk cache keeps.
internal fun signboardImageLoader(
    context: PlatformContext,
    client: HttpClient,
    onRefused: () -> Unit,
): ImageLoader =
    ImageLoader
        .Builder(context)
        // What it is made of is listed here, so that no library adds a second client of its own.
        .serviceLoaderEnabled(false)
        .components {
            add(
                NetworkFetcher.Factory(
                    networkClient = { PatientNetworkClient(client.asNetworkClient(), onRefused) },
                    cacheStrategy = { KeepPicturesOnly },
                ),
            )
            add(SvgDecoder.Factory())
        }.diskCache {
            DiskCache
                .Builder()
                .directory(context.cacheDir.resolve("signboards"))
                .maxSizeBytes(CACHE_MAX_BYTES)
                .build()
        }.build()
