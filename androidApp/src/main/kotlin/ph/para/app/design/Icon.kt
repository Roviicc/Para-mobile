package ph.para.app.design

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp

/**
 * One of the website's icons.
 *
 * @param name what TalkBack reads. Null beside words that say the same, which it then skips.
 */
@Composable
internal fun Icon(
    @DrawableRes icon: Int,
    size: Dp,
    color: Color,
    modifier: Modifier = Modifier,
    name: String? = null,
) {
    Image(
        painter = painterResource(icon),
        contentDescription = name,
        modifier = modifier.size(size),
        colorFilter = ColorFilter.tint(color),
    )
}
