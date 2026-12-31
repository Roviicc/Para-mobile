package ph.para.app.spike

import android.os.SystemClock
import android.util.Log
import org.maplibre.android.maps.MapView
import java.util.Locale

private const val NANOS_PER_MILLI = 1_000_000.0
private const val FRAMES_PER_REPORT = 60

/** A longer gap than this is the map resting between moves, not a slow frame. */
private const val RESTING_MS = 1_000.0

/**
 * Logs how long the map takes to first draw whole, and how far apart its frames come while it
 * moves. `dumpsys gfxinfo` can't say: it counts the app's own frames, not the map's.
 *
 * MapLibre calls its listeners on the main thread, so nothing here is guarded.
 */
internal class SpikeFrameLog {
    private val openedAt = SystemClock.elapsedRealtime()
    private val gapsMs = mutableListOf<Double>()
    private var lastFrameNanos: Long? = null
    private var hasDrawnWhole = false

    fun listenTo(mapView: MapView) {
        mapView.addOnDidFinishRenderingFrameListener(
            MapView.OnDidFinishRenderingFrameListener { _, _, _ -> onFrame() },
        )
        mapView.addOnDidFinishRenderingMapListener { fully -> if (fully) onDrawnWhole() }
    }

    private fun onDrawnWhole() {
        if (hasDrawnWhole) return
        hasDrawnWhole = true
        val tookMs = SystemClock.elapsedRealtime() - openedAt
        Log.i(SPIKE_LOG_TAG, "First whole map after $tookMs ms")
    }

    private fun onFrame() {
        val now = System.nanoTime()
        lastFrameNanos?.let { last ->
            val gap = (now - last) / NANOS_PER_MILLI
            if (gap < RESTING_MS) gapsMs += gap
        }
        lastFrameNanos = now
        if (gapsMs.size == FRAMES_PER_REPORT) report()
    }

    private fun report() {
        val sorted = gapsMs.sorted()
        val median = sorted[sorted.size / 2]
        val slowest = sorted.last()
        Log.i(
            SPIKE_LOG_TAG,
            "$FRAMES_PER_REPORT frames: median %.0f ms apart, slowest %.0f ms"
                .format(Locale.ROOT, median, slowest),
        )
        gapsMs.clear()
    }
}
