package ph.para.app.map

import android.content.Context
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import org.maplibre.android.MapLibre
import org.maplibre.android.module.http.HttpRequestUtil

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

/** Readies the library, before its first map. Again does nothing more. */
internal fun startMapLibre(context: Context) {
    MapLibre.getInstance(context)
    HttpRequestUtil.setOkHttpClient(mapClient)
}
