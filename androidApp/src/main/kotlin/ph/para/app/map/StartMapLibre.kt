package ph.para.app.map

import android.content.Context
import android.util.Log
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import org.maplibre.android.MapLibre
import org.maplibre.android.module.http.HttpRequestUtil
import org.maplibre.android.offline.OfflineManager

/** As many as the library's own client sends at once. */
private const val REQUESTS_AT_ONCE = 20

/** One for the whole app: each has threads and connections of its own. */
private val mapClient by lazy {
    OkHttpClient
        .Builder()
        .dispatcher(Dispatcher().apply { maxRequestsPerHost = REQUESTS_AT_ONCE })
        .addInterceptor(PoliteRequests)
        .build()
}

private const val BYTES_PER_MB = 1024L * 1024

/** How much of the map a commuter has looked at is kept, for when they have no signal. */
private const val VIEWED_TILES_BYTES = 100 * BYTES_PER_MB

/** Readies the library, before its first map. Again does nothing more. */
internal fun startMapLibre(context: Context) {
    MapLibre.getInstance(context)
    HttpRequestUtil.setOkHttpClient(mapClient)
    // The library keeps them by itself, in the app's files and not its cache folder, which Android
    // may empty. It lets go of the longest unseen first, and forgets this size as the app ends.
    OfflineManager.getInstance(context).setMaximumAmbientCacheSize(VIEWED_TILES_BYTES, TellsTheLog)
}

private object TellsTheLog : OfflineManager.FileSourceCallback {
    override fun onSuccess() = Unit

    override fun onError(message: String) {
        // The map still draws, with the library's own smaller size.
        Log.w("ParaMap", "The size of the kept tiles could not be set: $message")
    }
}
