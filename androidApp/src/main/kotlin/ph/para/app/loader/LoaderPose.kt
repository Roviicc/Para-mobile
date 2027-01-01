package ph.para.app.loader

import ph.para.app.design.CssEasings

private const val BOB_MS = 300
private const val BOB_DP = -1.5f

/** Three drawings of the body take turns, so that its edges seem to boil. */
private const val CUTS = 3
private const val CUT_MS = 150

private const val ROLL_MS = 600
private const val ROLL_DEGREES = 90f
private const val DASHES_DP = -24f

/** After this long every part is where it began. */
internal const val LOADER_ROUND_MS = 1800

/**
 * Where the loader's jeepney is in its drive (map-loader.css).
 *
 * @property bobDp how far its body is lifted.
 * @property cut which drawing of the body shows.
 * @property wheelDegrees how far its wheels have turned, which look the same each quarter.
 * @property dashesDp how far the road's dashes have gone by.
 */
internal class LoaderPose(
    val bobDp: Float,
    val cut: Int,
    val wheelDegrees: Float,
    val dashesDp: Float,
) {
    companion object {
        val Still = LoaderPose(bobDp = 0f, cut = 0, wheelDegrees = 0f, dashesDp = 0f)

        fun at(ms: Float): LoaderPose {
            val rolled = ms % ROLL_MS / ROLL_MS
            // Up in the first half, and down in the second.
            val bob = ms % BOB_MS / (BOB_MS / 2f)
            val lifted = CssEasings.easeInOut.transform(if (bob <= 1) bob else bob - 1)
            return LoaderPose(
                bobDp = BOB_DP * if (bob <= 1) lifted else 1 - lifted,
                cut = (ms / CUT_MS).toInt() % CUTS,
                wheelDegrees = ROLL_DEGREES * rolled,
                dashesDp = DASHES_DP * rolled,
            )
        }
    }
}
