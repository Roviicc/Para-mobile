package ph.para.app.map

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.util.DisplayMetrics
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.createBitmap
import ph.para.app.design.ParaColors

private const val PIXELS_PER_DP = 3f

/** The picture is wider than the dot, for its shadow. The sizes are the website's, in dp. */
private const val ACROSS = 54f
private const val RING = 19f
private const val FACE = 14f
private const val SHADOW_BLUR = 7f
private const val SHADOW_DOWN = 2f
private val shadow = Color(0x7A011B55)

private const val EYES_APART = 3.6f
private const val EYES_UP = 2.5f
private const val EYE_WIDE = 1.9f
private const val EYE_TALL = 2.9f

/** The commuter's dot: Para's violet in a white ring, looking back with its two eyes. */
internal fun locatorDot(): Bitmap {
    val across = (ACROSS * PIXELS_PER_DP).toInt()
    return createBitmap(across, across).apply {
        density = (DisplayMetrics.DENSITY_DEFAULT * PIXELS_PER_DP).toInt()
        val canvas = Canvas(this)
        canvas.scale(PIXELS_PER_DP, PIXELS_PER_DP)
        canvas.translate(ACROSS / 2, ACROSS / 2)
        val ring = fill(Color.White)
        ring.setShadowLayer(SHADOW_BLUR, 0f, SHADOW_DOWN, shadow.toArgb())
        canvas.drawCircle(0f, 0f, RING, ring)
        canvas.drawCircle(0f, 0f, FACE, fill(ParaColors.brandSurface))
        listOf(-EYES_APART, EYES_APART).forEach { x ->
            canvas.drawOval(
                x - EYE_WIDE,
                -EYES_UP - EYE_TALL,
                x + EYE_WIDE,
                -EYES_UP + EYE_TALL,
                fill(Color.White),
            )
        }
    }
}

private fun fill(color: Color) = Paint(Paint.ANTI_ALIAS_FLAG).also { it.color = color.toArgb() }
