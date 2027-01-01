package ph.para.app.trip

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ph.para.app.design.Icon
import ph.para.app.design.ParaText
import ph.para.app.design.ParaTextSizes
import ph.para.app.design.textStyle

@Composable
internal fun StopSign(
    kind: StopSignKind,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .background(kind.fill, CircleShape)
            .padding(start = 4.dp, top = 2.dp, end = 6.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(kind.icon, 16.dp, kind.ink)
        ParaText(
            stringResource(kind.word),
            style = textStyle(ParaTextSizes.sm, FontWeight.SemiBold, kind.ink),
        )
    }
}
