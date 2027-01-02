package ph.para.app.locator

import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.SweepGradient
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import ph.para.app.design.ParaColors
import kotlin.math.roundToInt

/** How far the beam goes from the dot's middle (locator.css). */
internal val BEAM_LONG = 72.dp

private const val STRENGTH = 0.7f

/** It is whole to this share of its length, and fades to nothing from there. */
private const val WHOLE_TO = 0.28f

/** Its soft sides, in degrees from the left one's start: 60° lie between their middles. */
private const val STARTS_AT = -38f
private const val WHOLE_FROM_DEGREES = 16f
private const val WHOLE_TO_DEGREES = 60f
private const val ENDS_AT_DEGREES = 76f

/** Android's sweep starts at three o'clock, and CSS's at twelve. */
private const val TO_TWELVE = -90f
private const val TURN_ROUND = 360f

/** It is soft all over, so it needs no more pixels than this to a dp. */
private const val PICTURE_SCALE = 2

/** The beam pointing up, white, as a picture: both its fades can't be one brush. */
internal fun beamPicture(): ImageBitmap {
    val middle = BEAM_LONG.value * PICTURE_SCALE
    val across = (middle * 2).toInt()
    val bitmap = createBitmap(across, across)
    val canvas = Canvas(bitmap)
    val lit = Color.White.copy(alpha = STRENGTH).toArgb()
    val none = Color.White.copy(alpha = 0f).toArgb()
    val whole = Color.White.toArgb()
    val along =
        RadialGradient(
            middle,
            middle,
            middle,
            intArrayOf(lit, lit, none),
            floatArrayOf(0f, WHOLE_TO, 1f),
            Shader.TileMode.CLAMP,
        )
    val sides = floatArrayOf(0f, WHOLE_FROM_DEGREES, WHOLE_TO_DEGREES, ENDS_AT_DEGREES, TURN_ROUND)
    val round =
        SweepGradient(
            middle,
            middle,
            intArrayOf(none, whole, whole, none, none),
            FloatArray(sides.size) { sides[it] / TURN_ROUND },
        )
    round.setLocalMatrix(Matrix().apply { setRotate(TO_TWELVE + STARTS_AT, middle, middle) })
    canvas.drawPaint(Paint().apply { shader = along })
    canvas.drawPaint(
        Paint().apply {
            shader = round
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        },
    )
    return bitmap.asImageBitmap()
}

/**
 * The way the phone faces, out of the dot's middle.
 *
 * @param heading in degrees clockwise from north, which is up on what this is drawn on.
 * @param isSpent as grey as the dot is then.
 */
internal fun DrawScope.drawBeam(
    picture: ImageBitmap,
    heading: Float,
    isSpent: Boolean,
) = rotate(heading) {
    val color =
        if (isSpent) ParaColors.contentDisabled else ParaColors.mapLocatorIndicatorOverlayBorder
    val long = BEAM_LONG.toPx()
    val from = center - Offset(long, long)
    val across = (long * 2).roundToInt()
    drawImage(
        picture,
        dstOffset = IntOffset(from.x.roundToInt(), from.y.roundToInt()),
        dstSize = IntSize(across, across),
        colorFilter = ColorFilter.tint(color),
    )
}
