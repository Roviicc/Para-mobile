package ph.para.app.placeholder

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp

/** The least a finger can hit, by Android's own guidance. */
private val TouchTarget = 48.dp

/** Underlined words to tap. Not a design: it only has to be seen and read out as a button. */
@Composable
internal fun PlaceholderButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier.clickable(role = Role.Button, onClick = onClick).heightIn(min = TouchTarget),
        contentAlignment = Alignment.CenterStart,
    ) {
        BasicText(text, style = TextStyle(textDecoration = TextDecoration.Underline))
    }
}

/**
 * Has TalkBack read out the words in it when they change, as nothing else tells it that they did.
 * It has to be there before they are: words that come with a container of their own are not read.
 */
@Composable
internal fun Announced(
    modifier: Modifier = Modifier,
    words: @Composable () -> Unit,
) {
    Column(modifier.semantics { liveRegion = LiveRegionMode.Polite }) { words() }
}
