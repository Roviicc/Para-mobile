package ph.para.app.screen

import androidx.compose.runtime.Composable
import ph.para.app.sheet.Rise
import ph.para.app.sheet.rememberRise

/** What lies over everything else now, and how it comes and goes. */
internal class Cover(
    val over: Over,
    val rise: Rise,
)

/** @param over null once it is closed. The settings are there until they have sunk out of sight. */
@Composable
internal fun rememberCover(over: Over?): Cover? {
    val rise = rememberRise(isOpen = over == Over.Settings)
    val inSight = over ?: Over.Settings.takeIf { rise.isInSight }
    return inSight?.let { Cover(it, rise) }
}
