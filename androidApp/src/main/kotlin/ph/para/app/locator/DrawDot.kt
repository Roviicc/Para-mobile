package ph.para.app.locator

import android.util.DisplayMetrics
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import ph.para.app.design.ParaColors
import kotlin.math.roundToInt

/** The dot is drawn 24 across in a ring of 4, and grown to 28 with all that is on it. */
private const val GROWN = 28f / 24
private val FACE = 12.dp
private val RING = 16.dp

/** From the dot's middle to its ring's edge. */
internal val DOT_RADIUS = RING * GROWN

/** What the dot takes up, with its shadow and the room it hops in. */
internal val DOT_ROOM = 72.dp

/** The website's `--shadow-locator-dot-shadow`. */
private const val SHADOW_BLUR = 4f
private const val SHADOW_DOWN = 2f
private const val SHADOW_COLOR = 0x7A011B55
private const val PICTURE_SCALE = 3f

/** Each eye's middle from the dot's, where a face looks straight out. */
private val EYES_APART = 3.475.dp
private val EYES_UP = 2.67.dp
private val EYE = Size(4f, 6f)

/** Smiling or cross, an eye is 5 across, and one that smiles as tall. */
private val WIDE_EYE = Size(5f, 6f)
private val ROUND_EYE = Size(5f, 5f)
private const val SMILE_STROKE = 1.6f
private const val SMILE_FROM_DEGREES = 180f
private const val SLANT_ROUND = 0.35f
private const val SLANT_DOWN = 0.45f
private const val CROSS_LONG = 6f
private const val CROSS_DEGREES = 45f

/** The ring and its shadow, as a picture: Android draws such a shadow itself only from version 9. */
internal fun dotRing(): ImageBitmap {
    val across = (DOT_ROOM.value * PICTURE_SCALE).toInt()
    val bitmap = createBitmap(across, across)
    bitmap.density = (DisplayMetrics.DENSITY_DEFAULT * PICTURE_SCALE).toInt()
    val canvas = android.graphics.Canvas(bitmap)
    canvas.scale(PICTURE_SCALE * GROWN, PICTURE_SCALE * GROWN)
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    paint.color = ParaColors.surface.toArgb()
    paint.setShadowLayer(SHADOW_BLUR, 0f, SHADOW_DOWN, SHADOW_COLOR)
    val middle = DOT_ROOM.value / 2 / GROWN
    canvas.drawCircle(middle, middle, RING.value, paint)
    return bitmap.asImageBitmap()
}

/** The commuter's dot, its middle in the middle of what it is drawn on. */
internal fun DrawScope.drawDot(
    ring: ImageBitmap,
    body: Body,
    eyes: Eyes,
    look: Offset,
) = shaped(body) {
    drawRing(ring)
    scale(GROWN) {
        drawCircle(ParaColors.brandSurface, FACE.toPx())
        drawEyes(eyes, look)
    }
}

/** The dot while nothing is worked out from where it is: grey and still, its eyes crossed out. */
internal fun DrawScope.drawSpentDot(ring: ImageBitmap) {
    drawRing(ring)
    scale(GROWN) {
        drawCircle(ParaColors.contentDisabled, FACE.toPx())
        val half = CROSS_LONG.dp.toPx() / 2
        eyeMiddles(Offset.Zero, ROUND_EYE).forEach { middle ->
            listOf(CROSS_DEGREES, -CROSS_DEGREES).forEach { degrees ->
                rotate(degrees, middle) {
                    drawLine(
                        ParaColors.surface,
                        middle - Offset(half, 0f),
                        middle + Offset(half, 0f),
                        SMILE_STROKE.dp.toPx(),
                        StrokeCap.Round,
                    )
                }
            }
        }
    }
}

private fun DrawScope.shaped(
    body: Body,
    draw: DrawScope.() -> Unit,
) {
    drawContext.transform.translate(body.x.dp.toPx() * GROWN, body.y.dp.toPx() * GROWN)
    scale(body.wide, body.tall, block = draw)
    drawContext.transform.translate(-body.x.dp.toPx() * GROWN, -body.y.dp.toPx() * GROWN)
}

private fun DrawScope.drawRing(ring: ImageBitmap) {
    val across = DOT_ROOM.toPx()
    val from = center - Offset(across / 2, across / 2)
    drawImage(
        ring,
        dstOffset = IntOffset(from.x.roundToInt(), from.y.roundToInt()),
        dstSize = IntSize(across.roundToInt(), across.roundToInt()),
    )
}

/** Where the two eyes' middles are. A wider one grows to the right, and a shorter one from its top. */
private fun DrawScope.eyeMiddles(
    at: Offset,
    eye: Size,
): List<Offset> {
    val down = at.y.dp.toPx() - EYES_UP.toPx() + ((eye.height - EYE.height) / 2).dp.toPx()
    val grown = ((eye.width - EYE.width) / 2).dp.toPx()
    return listOf(-EYES_APART.toPx(), EYES_APART.toPx()).map {
        center + Offset(it + at.x.dp.toPx() + grown, down)
    }
}

/** A pair of eyes round the middle, white. */
internal fun DrawScope.drawEyes(
    eyes: Eyes,
    look: Offset = Offset.Zero,
) {
    val eye =
        when (eyes.shape) {
            EyeShape.Oval -> EYE
            EyeShape.Arch -> ROUND_EYE
            EyeShape.Slant -> WIDE_EYE
        }
    val (first, second) = eyeMiddles(Offset(eyes.x, eyes.y) + look, eye)
    scale(
        eyes.first.wide,
        eyes.first.tall,
        first,
    ) { drawEye(eyes.shape, eye, first, isFirst = true) }
    scale(eyes.second.wide, eyes.second.tall, second) {
        drawEye(eyes.shape, eye, second, isFirst = false)
    }
}

private fun DrawScope.drawEye(
    shape: EyeShape,
    eye: Size,
    middle: Offset,
    isFirst: Boolean,
) {
    val size = Size(eye.width.dp.toPx(), eye.height.dp.toPx())
    val from = middle - Offset(size.width / 2, size.height / 2)
    when (shape) {
        EyeShape.Oval -> {
            drawRoundRect(ParaColors.surface, from, size, CornerRadius(size.width / 2))
        }

        EyeShape.Arch -> {
            val stroke = SMILE_STROKE.dp.toPx()
            drawArc(
                ParaColors.surface,
                startAngle = SMILE_FROM_DEGREES,
                sweepAngle = SMILE_FROM_DEGREES,
                useCenter = false,
                topLeft = from + Offset(stroke / 2, stroke / 2),
                size = Size(size.width - stroke, size.height - stroke),
                style = Stroke(stroke),
            )
        }

        EyeShape.Slant -> {
            drawPath(slanted(Rect(from, size), isFirst), ParaColors.surface)
        }
    }
}

/** A round eye, its top cut on a slope down to the middle of the face. */
private fun slanted(
    eye: Rect,
    isFirst: Boolean,
): Path {
    val round =
        Path().apply {
            val corner = CornerRadius(eye.width * SLANT_ROUND, eye.height * SLANT_ROUND)
            addRoundRect(RoundRect(eye, corner))
        }
    val low = eye.top + eye.height * SLANT_DOWN
    val cut =
        Path().apply {
            moveTo(eye.left, if (isFirst) eye.top else low)
            lineTo(eye.right, if (isFirst) low else eye.top)
            lineTo(eye.right, eye.bottom)
            lineTo(eye.left, eye.bottom)
            close()
        }
    return Path.combine(PathOperation.Intersect, round, cut)
}
