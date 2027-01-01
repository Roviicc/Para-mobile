package ph.para.app.offline

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ph.para.app.R
import ph.para.app.design.ButtonVoice
import ph.para.app.design.PillButton
import ph.para.app.design.fadesInWith

/** What can be done with the map on the phone: removing it, which is asked about once more. */
@Composable
internal fun Removal(
    isRemoving: Boolean,
    onRemoving: (Boolean) -> Unit,
    onRemove: () -> Unit,
) {
    Box(Modifier.fadesInWith(isRemoving)) {
        if (isRemoving) {
            RemovalAnswers(onCancel = { onRemoving(false) }, onRemove)
        } else {
            val remove = stringResource(R.string.offline_remove)
            PillButton(remove, onClick = { onRemoving(true) }, isSmall = true)
        }
    }
}

/**
 * Remove stands at the far end, out from under the finger that tapped the button before it. Large
 * letters can bring the two together, and then [SecondTap] alone keeps them apart.
 */
@Composable
private fun RemovalAnswers(
    onCancel: () -> Unit,
    onRemove: () -> Unit,
) {
    val secondTap = rememberSecondTap()
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PillButton(
            stringResource(R.string.cancel),
            onClick = { secondTap.guard(onCancel) },
            voice = ButtonVoice.Plain,
            isSmall = true,
        )
        Spacer(Modifier.weight(1f))
        PillButton(
            stringResource(R.string.remove),
            onClick = { secondTap.guard(onRemove) },
            isSmall = true,
        )
    }
}
