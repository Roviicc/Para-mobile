package ph.para.app.map

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.util.DisplayMetrics
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.createBitmap
import kotlin.math.sin
import kotlin.math.tan

/** How wide the picture is across the line, before the map fits it to the line's width. */
internal const val CHEVRON_ACROSS_DP = 16f

private const val PIXELS_PER_DP = 4

/** As the website shapes it (chevrons.ts): a thick V, its arms cut off at the line's edges. */
private const val STROKE_SHARE = 0.7f
private val armRadians = Math.toRadians(40.0).toFloat()

/** A chevron pointing right, which is along the line once the map turns it. */
internal fun chevron(color: Color): Bitmap {
    val across = CHEVRON_ACROSS_DP * PIXELS_PER_DP
    val half = across / 2
    val reach = half / tan(armRadians)
    val inner = across * STROKE_SHARE / sin(armRadians)
    val length = reach + inner
    val shape =
        Path().apply {
            moveTo(length, half)
            lineTo(length - reach, across)
            lineTo(0f, across)
            lineTo(reach, half)
            lineTo(0f, 0f)
            lineTo(length - reach, 0f)
            close()
        }
    return createBitmap(length.toInt(), across.toInt()).apply {
        density = DisplayMetrics.DENSITY_DEFAULT * PIXELS_PER_DP
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).also { it.color = color.toArgb() }
        Canvas(this).drawPath(shape, paint)
    }
}
