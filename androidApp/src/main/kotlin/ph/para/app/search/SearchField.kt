package ph.para.app.search

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import ph.para.app.R
import ph.para.app.design.Icon
import ph.para.app.design.ParaColors
import ph.para.app.design.ParaRadii
import ph.para.app.design.ParaText
import ph.para.app.design.ParaTextSizes
import ph.para.app.design.textStyle

private val Shape = RoundedCornerShape(ParaRadii.xl)
private val Hint = textStyle(ParaTextSizes.baseLower, color = ParaColors.textTertiary)

/** The field at rest, over the first cards. A tap opens the search. */
@Composable
internal fun SearchBar(
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FieldRow(modifier.clickable(role = Role.Button, onClick = onOpen)) {
        ParaText(stringResource(R.string.search_hint), Modifier.weight(1f), Hint, maxLines = 1)
    }
}

/** The field being typed in, with Cancel beside it. It takes the keyboard as it comes. */
@Composable
internal fun SearchField(
    typed: String,
    onType: (String) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focus = remember { FocusRequester() }
    val name = stringResource(R.string.search)
    LaunchedEffect(focus) { focus.requestFocus() }
    Row(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FieldRow(Modifier.weight(1f).border(2.dp, ParaColors.brandSurface, Shape)) {
            Box(Modifier.weight(1f)) {
                if (typed.isEmpty()) {
                    ParaText(
                        stringResource(R.string.search_hint),
                        style = Hint,
                        maxLines = 1,
                    )
                }
                BasicTextField(
                    value = typed,
                    onValueChange = onType,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .focusRequester(focus)
                            .semantics { contentDescription = name },
                    textStyle = textStyle(ParaTextSizes.baseLower),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    singleLine = true,
                    cursorBrush = SolidColor(ParaColors.brandSurface),
                )
            }
            if (typed.isNotEmpty()) {
                Icon(
                    R.drawable.ic_close,
                    20.dp,
                    ParaColors.textPrimary,
                    Modifier.clickable(role = Role.Button) { onType("") },
                    name = stringResource(R.string.search_clear),
                )
            }
        }
        ParaText(
            stringResource(R.string.cancel),
            Modifier.clickable(role = Role.Button, onClick = onCancel).padding(vertical = 8.dp),
            textStyle(ParaTextSizes.baseLower, color = ParaColors.brandSurface),
        )
    }
}

@Composable
private fun FieldRow(
    modifier: Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier
            .fillMaxWidth()
            .background(ParaColors.bgFillSecondary, Shape)
            .heightIn(min = 40.dp)
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(R.drawable.ic_search, 20.dp, ParaColors.textPrimary)
        content()
    }
}
