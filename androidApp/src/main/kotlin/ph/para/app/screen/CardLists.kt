package ph.para.app.screen

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember

/** Where the first lists were left, under what was opened from them. Other cards start at their top. */
@Stable
internal class CardLists(
    val near: LazyListState,
    val found: LazyListState,
)

@Composable
internal fun rememberCardLists(): CardLists {
    val near = rememberLazyListState()
    val found = rememberLazyListState()
    return remember(near, found) { CardLists(near, found) }
}
