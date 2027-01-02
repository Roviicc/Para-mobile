package ph.para.app.search

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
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
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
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

/**
 * The field being typed in, with Cancel beside it. Empty, it takes the keyboard as it comes.
 *
 * @param onTap a finger tapped it, and did not only drag the card by it.
 */
@Composable
internal fun SearchField(
    typed: String,
    onType: (String) -> Unit,
    onTap: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focus = remember { FocusRequester() }
    val name = stringResource(R.string.search)
    val field = rememberTextFieldState(typed)
    val currentOnType by rememberUpdatedState(onType)
    val keyboard = LocalSoftwareKeyboardController.current
    // Back from a result, the words are there and the keyboard stays down. Turned, it stays up.
    var hasFocus by rememberSaveable { mutableStateOf(typed.isEmpty()) }
    val takesFocus = remember { hasFocus }
    LaunchedEffect(focus) { if (takesFocus) focus.requestFocus() }
    LaunchedEffect(field) { snapshotFlow { field.text.toString() }.collect { currentOnType(it) } }
    Row(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FieldRow(Modifier.weight(1f).border(2.dp, ParaColors.brandSurface, Shape)) {
            Box(Modifier.weight(1f)) {
                if (field.text.isEmpty()) {
                    ParaText(stringResource(R.string.search_hint), style = Hint, maxLines = 1)
                }
                BasicTextField(
                    state = field,
                    interactionSource = tapsTo(onTap),
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .focusRequester(focus)
                            .onFocusChanged { hasFocus = it.isFocused }
                            .semantics { contentDescription = name },
                    textStyle = textStyle(ParaTextSizes.baseLower),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    onKeyboardAction = { keyboard?.hide() },
                    lineLimits = TextFieldLineLimits.SingleLine,
                    cursorBrush = SolidColor(ParaColors.brandSurface),
                )
            }
            if (field.text.isNotEmpty()) {
                Icon(
                    R.drawable.ic_close,
                    20.dp,
                    ParaColors.textPrimary,
                    Modifier.clickable(role = Role.Button) {
                        field.clearText()
                        focus.requestFocus()
                    },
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

/** Tells of a finger that lifts where it came down. One that drags is not told of. */
@Composable
private fun tapsTo(onTap: () -> Unit): MutableInteractionSource {
    val presses = remember { MutableInteractionSource() }
    val currentOnTap by rememberUpdatedState(onTap)
    LaunchedEffect(presses) {
        presses.interactions.collect { if (it is PressInteraction.Release) currentOnTap() }
    }
    return presses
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
