package ph.para.shared.data

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp

/**
 * The client the published map is asked for with on Android. Make one and keep it for as long as
 * the app runs: each has threads and connections of its own.
 *
 * It has no cache. The copies and their ETags are [PublishedMapSource]'s to keep.
 */
public fun androidHttpClient(): HttpClient = HttpClient(OkHttp)
