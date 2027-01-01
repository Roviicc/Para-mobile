package ph.para.app.design

import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext

/**
 * Whether the commuter asked the phone for no animations, as the website reads
 * `prefers-reduced-motion`. What moves then only changes: the same end, with no way there.
 *
 * Compose's own animations already end at once. This is for what they don't cover: a move that
 * repeats, one the map makes, and a throw, which would carry a sheet on.
 */
internal val LocalIsStill = staticCompositionLocalOf { false }

/** Gives [LocalIsStill] to all that is under it, and follows the phone's setting. */
@Composable
internal fun Stillness(content: @Composable () -> Unit) {
    val resolver = LocalContext.current.contentResolver
    val scale = Settings.Global.ANIMATOR_DURATION_SCALE

    fun isAskedFor() = Settings.Global.getFloat(resolver, scale, 1f) == 0f

    var isStill by remember { mutableStateOf(isAskedFor()) }
    DisposableEffect(resolver) {
        val observer =
            object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) {
                    isStill = isAskedFor()
                }
            }
        resolver.registerContentObserver(Settings.Global.getUriFor(scale), false, observer)
        onDispose { resolver.unregisterContentObserver(observer) }
    }
    CompositionLocalProvider(LocalIsStill provides isStill, content = content)
}
