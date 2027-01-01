package ph.para.app.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * A switch in a grey box of its own, its words beside it and the two of them one control.
 *
 * @param why what it does, under its name.
 * @param below what belongs to it, and is a control of its own.
 */
@Composable
internal fun SwitchBox(
    words: String,
    isOn: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    why: String? = null,
    below: @Composable () -> Unit = {},
) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(ParaRadii.xl2))
            .background(ParaColors.bgFillSecondary),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .toggleable(isOn, role = Role.Switch) { onToggle() }
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                ParaText(words, style = textStyle(ParaTextSizes.baseLower, FontWeight.Bold))
                val quieter = textStyle(ParaTextSizes.sm, color = ParaColors.textSecondary)
                why?.let { ParaText(it, style = quieter) }
            }
            Switch(isOn)
        }
        below()
    }
}
