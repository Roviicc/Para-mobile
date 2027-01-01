package ph.para.app.trip

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import coil3.request.ImageRequest
import coil3.size.Dimension
import ph.para.app.R
import ph.para.app.design.ParaColors
import ph.para.app.design.ParaRadii
import ph.para.app.design.ParaShadows
import ph.para.app.design.ParaText
import ph.para.app.design.ParaTextSizes
import ph.para.app.design.surface
import ph.para.app.design.textStyle
import ph.para.shared.data.PublishedMapAddresses
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import coil3.size.Size as PictureSize

private const val COLUMNS = 3

/** Most boards' width over height: the room one takes until it is drawn and its own is known. */
private const val USUAL_SHAPE = 98f / 40f

/** The website's `--gradient-signboard`: its angle, and where its two colours stop. */
private const val GRADIENT_DEGREES = -66.06f
private const val GRADIENT_FROM = 0.01567f
private const val GRADIENT_TO = 0.96433f
private const val HALF_TURN_DEGREES = 180f

/**
 * A direction's signboards, drawn as Para drew them, in three columns whatever their number.
 * Their licence allows no change to them, so nothing here tints, crops or stretches one.
 *
 * @param signboards file names, in order. Not empty.
 * @param to where the boards say the ride goes, or null on a loop.
 */
@Composable
internal fun SignboardCard(
    signboards: List<String>,
    to: String?,
    via: String?,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxWidth()
            .surface(RoundedCornerShape(ParaRadii.xl3), SignboardFill, ParaShadows.signboard)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.fillMaxWidth()) {
            ParaText(
                stringResource(R.string.trip_signboard),
                Modifier.semantics { heading() },
                textStyle(ParaTextSizes.baseLower, FontWeight.Bold),
            )
            if (to != null) {
                ParaText(
                    if (via == null) {
                        stringResource(R.string.trip_signboard_to, to)
                    } else {
                        stringResource(R.string.trip_signboard_to_via, to, via)
                    },
                    style = textStyle(ParaTextSizes.sm, color = ParaColors.textSecondary),
                )
            }
        }
        signboards.withIndex().chunked(COLUMNS).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { (at, name) ->
                    val spoken =
                        if (signboards.size > 1) {
                            stringResource(R.string.trip_signboard_of, at + 1, signboards.size)
                        } else {
                            stringResource(R.string.trip_signboard)
                        }
                    Signboard(name, spoken, Modifier.weight(1f))
                }
                repeat(COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/**
 * One board: a plain slot while it loads, and the words of [spoken] in its place if it can't be
 * had, as a browser shows a picture's other words.
 */
@Composable
private fun Signboard(
    name: String,
    spoken: String,
    modifier: Modifier = Modifier,
) {
    var state by remember(name) {
        mutableStateOf<AsyncImagePainter.State>(AsyncImagePainter.State.Empty)
    }
    val drawn = state as? AsyncImagePainter.State.Success
    val shape =
        drawn?.painter?.intrinsicSize?.let { it.width / it.height } ?: USUAL_SHAPE
    BoxWithConstraints(
        modifier
            .aspectRatio(shape)
            .semantics(mergeDescendants = true) {
                contentDescription = spoken
                role = Role.Image
            },
        contentAlignment = Alignment.Center,
    ) {
        if (drawn == null && state !is AsyncImagePainter.State.Error) {
            Box(Modifier.matchParentSize().background(ParaColors.surfaceTertiary))
        }
        val context = LocalContext.current
        val width = constraints.maxWidth
        val request =
            remember(name, width) {
                ImageRequest
                    .Builder(context)
                    .data(PublishedMapAddresses.signboardUrl(name))
                    // Drawn as wide as its column and as tall as its own shape makes it.
                    .size(PictureSize(Dimension(width), Dimension.Undefined))
                    .build()
            }
        AsyncImage(
            model = request,
            contentDescription = null,
            modifier = Modifier.matchParentSize(),
            onState = { state = it },
            contentScale = ContentScale.Fit,
        )
        if (state is AsyncImagePainter.State.Error) {
            ParaText(
                spoken,
                Modifier.clearAndSetSemantics {},
                textStyle(ParaTextSizes.xs, color = ParaColors.textSecondary),
            )
        }
    }
}

/** CSS's `linear-gradient` at an angle: its line is as long as reaches the box's far corners. */
private val SignboardFill =
    object : ShaderBrush() {
        override fun createShader(size: Size): Shader {
            val radians = GRADIENT_DEGREES * PI.toFloat() / HALF_TURN_DEGREES
            // CSS turns clockwise from straight up.
            val x = sin(radians)
            val y = -cos(radians)
            val half = (abs(size.width * x) + abs(size.height * y)) / 2f
            val middle = Offset(size.width / 2f, size.height / 2f)
            val reach = Offset(x * half, y * half)
            return LinearGradientShader(
                from = middle - reach,
                to = middle + reach,
                colors = listOf(ParaColors.surface, ParaColors.surfaceTertiary),
                colorStops = listOf(GRADIENT_FROM, GRADIENT_TO),
            )
        }
    }
