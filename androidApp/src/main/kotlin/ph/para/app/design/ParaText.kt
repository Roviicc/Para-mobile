package ph.para.app.design

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import ph.para.app.R

/** The family the website draws every word in. It has no ExtraBold, so none asks for it. */
private val Livvic =
    FontFamily(
        Font(R.font.livvic_regular, FontWeight.Normal),
        Font(R.font.livvic_medium, FontWeight.Medium),
        Font(R.font.livvic_semi_bold, FontWeight.SemiBold),
        Font(R.font.livvic_bold, FontWeight.Bold),
        Font(R.font.livvic_black, FontWeight.Black),
    )

/** CSS sets a line in the middle of its height, and keeps that height above the first line too. */
private val AsCssSetsLines =
    LineHeightStyle(
        alignment = LineHeightStyle.Alignment.Center,
        trim = LineHeightStyle.Trim.None,
    )

/**
 * A style of the website's type. In `sp`, so that it grows with the phone's own font size.
 *
 * @param lineHeight in place of the step's own, as CSS's `text-sm/5` writes it.
 */
internal fun textStyle(
    size: TextSize,
    weight: FontWeight = FontWeight.Normal,
    color: Color = ParaColors.textPrimary,
    lineHeight: Float = size.lineHeight,
): TextStyle =
    TextStyle(
        color = color,
        fontFamily = Livvic,
        fontSize = size.size.sp,
        fontWeight = weight,
        lineHeight = lineHeight.sp,
        lineHeightStyle = AsCssSetsLines,
    )

/** Words in the website's type, some of them in a style of their own. */
@Composable
internal fun ParaText(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    style: TextStyle = textStyle(ParaTextSizes.sm),
) = BasicText(text, modifier, style)

/** Words in the website's type. */
@Composable
internal fun ParaText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = textStyle(ParaTextSizes.sm),
    maxLines: Int = Int.MAX_VALUE,
) {
    BasicText(
        text = text,
        modifier = modifier,
        style = style,
        overflow = TextOverflow.Ellipsis,
        maxLines = maxLines,
    )
}
