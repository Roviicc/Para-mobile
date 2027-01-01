package ph.para.app.notices

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ph.para.app.R
import ph.para.app.design.Icon
import ph.para.app.design.ParaColors
import ph.para.app.design.ParaRadii
import ph.para.app.design.ParaShadows
import ph.para.app.design.ParaText
import ph.para.app.design.ParaTextSizes
import ph.para.app.design.PillButton
import ph.para.app.design.RoundIconButton
import ph.para.app.design.surface
import ph.para.app.design.textStyle

/**
 * Something the app has to say over the map, and what can be done about it.
 *
 * @property isSmall a pill with its title alone, which goes by itself.
 */
internal data class Message(
    val title: String,
    val body: String? = null,
    val isProblem: Boolean = false,
    @DrawableRes val icon: Int = R.drawable.ic_information,
    val action: Action? = null,
    val onClose: (() -> Unit)? = null,
    val isSmall: Boolean = false,
) {
    class Action(
        val name: String,
        val onDo: () -> Unit,
    )
}

/** The website's card at the top of the map. */
@Composable
internal fun MessageCard(
    message: Message,
    modifier: Modifier = Modifier,
) {
    val card =
        modifier
            .widthIn(max = 384.dp)
            .surface(RoundedCornerShape(ParaRadii.xl2), ParaColors.surface, ParaShadows.sm)
            // A finger on the card is not on the map under it.
            .pointerInput(Unit) {}
    if (message.isSmall) {
        SmallCard(message, card)
        return
    }
    Row(
        card.padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(message.icon, size = 24.dp, color = tone(message), Modifier.padding(top = 4.dp))
        Column(
            Modifier.weight(1f, fill = false).padding(top = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            ParaText(message.title, style = textStyle(ParaTextSizes.base, FontWeight.Bold))
            message.body?.let {
                ParaText(
                    it,
                    style = textStyle(ParaTextSizes.sm, color = ParaColors.contentSecondary),
                )
            }
        }
        message.action?.let { PillButton(it.name, it.onDo, isSmall = true) }
        message.onClose?.let {
            RoundIconButton(
                stringResource(R.string.close),
                R.drawable.ic_close,
                it,
                size = 32.dp,
                iconSize = 20.dp,
            )
        }
    }
}

@Composable
private fun SmallCard(
    message: Message,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.padding(start = 12.dp, top = 8.dp, end = 16.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(message.icon, size = 24.dp, color = tone(message))
        ParaText(message.title, style = textStyle(ParaTextSizes.base, FontWeight.Bold))
    }
}

private fun tone(message: Message): Color =
    if (message.isProblem) ParaColors.contentError else ParaColors.contentPrimary
